#include <BLEDevice.h>
#include <BLEServer.h>
#include <BLEUtils.h>
#include <BLE2902.h>
#include <ESP32Servo.h> 
#include <Preferences.h> 

// ================= PINI =================
#define LED_PIN 2
#define SERVO_BAZA_PIN 26 
#define SERVO_BRAT_PIN 25 
#define MAGNET_PIN 23     
#define BANDA_PIN 14      
#define SENZOR_PIN 12     

// ================= BLE =================
#define SERVICE_UUID_CMD      "0000180A-0000-1000-8000-00805F9B34FB"
#define CHAR_UUID_CMD         "0000180B-0000-1000-8000-00805F9B34FB"
#define SERVICE_UUID_FEEDBACK "0000180C-0000-1000-8000-00805F9B34FB"
#define CHAR_UUID_FEEDBACK    "0000180D-0000-1000-8000-00805F9B34FB"

// ================= LIMITE =================
#define BAZA_MIN 10
#define BAZA_MAX 170
#define BRAT_MIN 10
#define BRAT_MAX 95 

BLEServer* pServer = nullptr;
BLECharacteristic* pCmdCharacteristic = nullptr;
BLECharacteristic* pFeedbackCharacteristic = nullptr;
bool deviceConnected = false;

Servo servoBaza;
Servo servoBrat;
Preferences preferences; 

// POZITII
double posBazaCurenta = 90.0; 
double posBratCurenta = 90.0;
double posBazaTinta = 90.0;
double posBratTinta = 90.0;

// DIRECTII (-1, 0, 1)
int dirBaza = 0; 
int dirBrat = 0;
bool isAutoMove = false; 

// SETARI
int vitezaMiscare = 5;  
unsigned long timpUltimaMiscare = 0;
const unsigned long SERVO_UPDATE_INTERVAL = 20; 

// FIZICA (RAMP/BRAKE)
unsigned long rampStartBaza = 0, brakeStartBaza = 0;
bool brakingBaza = false;

unsigned long rampStartBrat = 0, brakeStartBrat = 0;
bool brakingBrat = false;

const int RAMP_DURATION = 500;  
const int BRAKE_DURATION = 300; 

// UTILE
int lastSensorState = -1; 
int lastSavedBaza = -1, lastSavedBrat = -1;
unsigned long momentConectare = 0;

// ================= VARIABILE PENTRU BANDA SI SENZOR =================
unsigned long ultimulFeedback = 0;
bool trebuieFeedbackFinal = false;
bool bandaDoritaPornita = false; // Memorează comanda voită din aplicație

void sendFeedback() {
  if (deviceConnected) {
    int sensorVal = !digitalRead(SENZOR_PIN); 
    char feedbackString[30];
    sprintf(feedbackString, "B:%d,A:%d,S:%d", (int)posBazaCurenta, (int)posBratCurenta, sensorVal);
    pFeedbackCharacteristic->setValue(feedbackString);
    pFeedbackCharacteristic->notify();
  }
}

void savePositionIfNeeded() {
    if (dirBaza == 0 && dirBrat == 0 && !isAutoMove && !brakingBaza && !brakingBrat) {
        if ((int)posBazaCurenta != lastSavedBaza) {
            preferences.putInt("baza", (int)posBazaCurenta);
            lastSavedBaza = (int)posBazaCurenta;
        }
        if ((int)posBratCurenta != lastSavedBrat) {
            preferences.putInt("brat", (int)posBratCurenta);
            lastSavedBrat = (int)posBratCurenta;
        }
    }
}

void setViteza(int v) {
  if (v < 1) v = 1; if (v > 10) v = 10;
  vitezaMiscare = v;
}

// ================= PRELUCRARE COMENZI =================
class MyCmdCallbacks: public BLECharacteristicCallbacks {
    void onWrite(BLECharacteristic *pCharacteristic) {
      String value = pCharacteristic->getValue();
      
      if (value.startsWith("MAGNET:")) digitalWrite(MAGNET_PIN, value.substring(7).toInt() == 1 ? HIGH : LOW);
      
      // ===== LOGICA NOUA PENTRU BANDA =====
      else if (value.startsWith("BANDA:")) {
          bandaDoritaPornita = (value.substring(6).toInt() == 1);
          
          if (bandaDoritaPornita) {
              // Daca senzorul E LIBER (HIGH), ii dam voie sa porneasca.
              // Daca placa e deja acolo, o lasam oprita.
              if (digitalRead(SENZOR_PIN) == HIGH) {
                  digitalWrite(BANDA_PIN, HIGH);
              }
          } else {
              // Daca primim comanda de oprire totala, oprim motorul
              digitalWrite(BANDA_PIN, LOW);
          }
      }
      
      else if (value.startsWith("SPEED:")) setViteza(value.substring(6).toInt());
      
      // --- GOTO / RESET ---
      else if (value.startsWith("GOTO:") || value == "RESET") {
        dirBaza = 0; dirBrat = 0; 
        brakingBaza = false; brakingBrat = false;
        isAutoMove = true;
        rampStartBaza = millis();

        if (value == "RESET") {
            posBazaTinta = 90; posBratTinta = 90;
        } else {
            int b, a, v;
            if (sscanf(value.c_str(), "GOTO:%d,%d,%d", &b, &a, &v) == 3) {
              posBazaTinta = constrain(b, BAZA_MIN, BAZA_MAX);
              posBratTinta = constrain(a, BRAT_MIN, BRAT_MAX);
              setViteza(v);
            }
        }
      } 
      // --- START MANUAL ---
      else if (value.startsWith("MOVE_START:")) {
          isAutoMove = false;
          if (value.endsWith("BASE_LEFT")) { if (dirBaza == 0 || brakingBaza) { rampStartBaza = millis(); brakingBaza = false; } dirBaza = -1; }
          else if (value.endsWith("BASE_RIGHT")) { if (dirBaza == 0 || brakingBaza) { rampStartBaza = millis(); brakingBaza = false; } dirBaza = 1; }
          else if (value.endsWith("ARM_UP")) { if (dirBrat == 0 || brakingBrat) { rampStartBrat = millis(); brakingBrat = false; } dirBrat = 1; }
          else if (value.endsWith("ARM_DOWN")) { if (dirBrat == 0 || brakingBrat) { rampStartBrat = millis(); brakingBrat = false; } dirBrat = -1; }
      }
      // --- STOP MANUAL ---
      else if (value.startsWith("MOVE_STOP")) { 
          if (value.endsWith(":BASE")) {
             if (dirBaza != 0 && !brakingBaza) { 
                 if (millis() - rampStartBaza < 250) { dirBaza = 0; brakingBaza = false; savePositionIfNeeded(); }
                 else { brakingBaza = true; brakeStartBaza = millis(); }
             }
          }
          else if (value.endsWith(":ARM")) {
             if (dirBrat != 0 && !brakingBrat) { 
                 if (millis() - rampStartBrat < 250) { dirBrat = 0; brakingBrat = false; savePositionIfNeeded(); }
                 else { brakingBrat = true; brakeStartBrat = millis(); }
             }
          }
          else { dirBaza = 0; dirBrat = 0; brakingBaza = false; brakingBrat = false; savePositionIfNeeded(); }
      }
    }
};

class MyServerCallbacks: public BLEServerCallbacks {
    void onConnect(BLEServer* pServer) {
      deviceConnected = true; digitalWrite(LED_PIN, HIGH); momentConectare = millis(); sendFeedback();
    };
    void onDisconnect(BLEServer* pServer) {
      deviceConnected = false; digitalWrite(LED_PIN, LOW); dirBaza = 0; dirBrat = 0; isAutoMove = false;
      BLEDevice::startAdvertising(); digitalWrite(MAGNET_PIN, LOW); digitalWrite(BANDA_PIN, LOW); bandaDoritaPornita = false;
    }
};

void setup() {
  Serial.begin(115200);
  pinMode(LED_PIN, OUTPUT); digitalWrite(LED_PIN, LOW);
  digitalWrite(MAGNET_PIN, LOW); pinMode(MAGNET_PIN, OUTPUT);
  pinMode(BANDA_PIN, OUTPUT); digitalWrite(BANDA_PIN, LOW); 
  
  // MODIFICARE IMPORTANTA AICI: Setăm pinul cu rezistența internă de PULLUP
  // Așa nu ai nevoie de rezistențe externe pentru lamele!
  pinMode(SENZOR_PIN, INPUT_PULLUP); 

  preferences.begin("robot-data", false); 
  posBazaCurenta = preferences.getInt("baza", 90);
  posBratCurenta = preferences.getInt("brat", 90);
  
  posBazaCurenta = constrain(posBazaCurenta, BAZA_MIN, BAZA_MAX);
  posBratCurenta = constrain(posBratCurenta, BRAT_MIN, BRAT_MAX);
  posBazaTinta = posBazaCurenta; posBratTinta = posBratCurenta;
  lastSavedBaza = (int)posBazaCurenta; lastSavedBrat = (int)posBratCurenta;

  servoBaza.write((int)posBazaCurenta); servoBrat.write((int)posBratCurenta);
  delay(50);
  servoBaza.attach(SERVO_BAZA_PIN, 500, 2500); servoBrat.attach(SERVO_BRAT_PIN, 500, 2500);

  BLEDevice::init("WemosD1_Robot_Final"); 
  pServer = BLEDevice::createServer();
  pServer->setCallbacks(new MyServerCallbacks());

  BLEService *pServiceCmd = pServer->createService(SERVICE_UUID_CMD);
  pCmdCharacteristic = pServiceCmd->createCharacteristic(CHAR_UUID_CMD, BLECharacteristic::PROPERTY_WRITE);
  pCmdCharacteristic->setCallbacks(new MyCmdCallbacks());
  pServiceCmd->start();

  BLEService *pServiceFeedback = pServer->createService(SERVICE_UUID_FEEDBACK);
  pFeedbackCharacteristic = pServiceFeedback->createCharacteristic(CHAR_UUID_FEEDBACK, BLECharacteristic::PROPERTY_READ | BLECharacteristic::PROPERTY_NOTIFY);
  pFeedbackCharacteristic->addDescriptor(new BLE2902());
  pServiceFeedback->start();

  BLEAdvertising *pAdvertising = BLEDevice::getAdvertising();
  pAdvertising->addServiceUUID(SERVICE_UUID_CMD); pAdvertising->addServiceUUID(SERVICE_UUID_FEEDBACK); pAdvertising->start();
}

void loop() {
  if (deviceConnected) {
    
    // =========================================================
    // MODIFICAREA PRINCIPALA: LOGICA AUTONOMA A BENZII
    // =========================================================
    int currentSensor = digitalRead(SENZOR_PIN); 
    
    if (currentSensor != lastSensorState) {
      lastSensorState = currentSensor;
      
      // Trimitem noul status către Android (pentru declansare secventa robot)
      sendFeedback(); 
      
      // Daca valoarea e LOW (0) => Placa metalica atinge cele 2 lamele
      if (currentSensor == LOW) {
          // Oprim banda instant (independent de aplicatie, hardware-safety)
          digitalWrite(BANDA_PIN, LOW);
          Serial.println("Placa detectata! Banda oprita.");
      } 
      // Daca valoarea e HIGH (1) => Robotul a ridicat placa (lamelele s-au eliberat)
      else if (currentSensor == HIGH) {
          // Repornim banda DOAR daca a fost lasata pornita din butonul aplicatiei
          if (bandaDoritaPornita) {
              digitalWrite(BANDA_PIN, HIGH);
              Serial.println("Placa eliberata! Banda porneste iar.");
          }
      }
    }

    // =========================================================
    // RESTUL LOGICII PENTRU MOTOARE
    // =========================================================
    if (millis() - timpUltimaMiscare > SERVO_UPDATE_INTERVAL) {
      timpUltimaMiscare = millis();
      bool s_a_miscat = false;

      double pasTarget = 0.2 + (vitezaMiscare * 0.28); 

      // 1. FIZICA BAZA
      double pasFinalBaza = 0;
      if (brakingBaza) {
          unsigned long elapsed = millis() - brakeStartBaza;
          if (elapsed < BRAKE_DURATION) pasFinalBaza = pasTarget * (1.0 - ((float)elapsed / BRAKE_DURATION));
          else { brakingBaza = false; dirBaza = 0; savePositionIfNeeded(); }
      } else if (dirBaza != 0) {
          unsigned long elapsed = millis() - rampStartBaza;
          float factor = (elapsed < RAMP_DURATION) ? (0.2 + ((float)elapsed / RAMP_DURATION) * 0.8) : 1.0;
          pasFinalBaza = pasTarget * factor;
      }

      // 2. FIZICA BRAT
      double pasFinalBrat = 0;
      if (brakingBrat) {
          unsigned long elapsed = millis() - brakeStartBrat;
          if (elapsed < BRAKE_DURATION) pasFinalBrat = pasTarget * (1.0 - ((float)elapsed / BRAKE_DURATION));
          else { brakingBrat = false; dirBrat = 0; savePositionIfNeeded(); }
      } else if (dirBrat != 0) {
          unsigned long elapsed = millis() - rampStartBrat;
          float factor = (elapsed < RAMP_DURATION) ? (0.2 + ((float)elapsed / RAMP_DURATION) * 0.8) : 1.0;
          pasFinalBrat = pasTarget * factor;
      }

      // 3. EXECUTIE MANUALA
      if (!isAutoMove) {
          if (pasFinalBaza > 0.01 && dirBaza != 0) { posBazaCurenta += (dirBaza * pasFinalBaza); s_a_miscat = true; }
          if (pasFinalBrat > 0.01 && dirBrat != 0) { posBratCurenta += (dirBrat * pasFinalBrat); s_a_miscat = true; }
          posBazaTinta = posBazaCurenta; posBratTinta = posBratCurenta;
      }
      // 4. EXECUTIE AUTOMATA (GOTO)
      else {
          unsigned long elapsed = millis() - rampStartBaza;
          float factorAuto = (elapsed < RAMP_DURATION) ? (0.2 + ((float)elapsed / RAMP_DURATION) * 0.8) : 1.0;
          double pasAuto = pasTarget * factorAuto;

          if (abs(posBazaTinta - posBazaCurenta) > 0.5) {
               if (posBazaTinta > posBazaCurenta) posBazaCurenta += min(pasAuto, posBazaTinta - posBazaCurenta);
               else posBazaCurenta -= min(pasAuto, posBazaCurenta - posBazaTinta);
               s_a_miscat = true;
          }
          if (abs(posBratTinta - posBratCurenta) > 0.5) {
               if (posBratTinta > posBratCurenta) posBratCurenta += min(pasAuto, posBratTinta - posBratCurenta);
               else posBratCurenta -= min(pasAuto, posBratCurenta - posBratTinta);
               s_a_miscat = true;
          }
          if (!s_a_miscat) { isAutoMove = false; savePositionIfNeeded(); }
      }

      if (s_a_miscat) {
        posBazaCurenta = constrain(posBazaCurenta, BAZA_MIN, BAZA_MAX);
        posBratCurenta = constrain(posBratCurenta, BRAT_MIN, BRAT_MAX);
        servoBaza.write((int)posBazaCurenta);
        servoBrat.write((int)posBratCurenta);
        
        trebuieFeedbackFinal = true; 

        if (millis() - ultimulFeedback >= 100) {
            sendFeedback();
            ultimulFeedback = millis();
        }
      } else {
        if (trebuieFeedbackFinal) {
            sendFeedback();
            trebuieFeedbackFinal = false; 
        }
      }
    }
  } else {
    delay(50);
  }
}