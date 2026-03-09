package com.example.l1.ui;

import android.annotation.SuppressLint;
import android.app.Application;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattDescriptor;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanFilter;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.l1.database.AppDao;
import com.example.l1.database.AppDatabase;
import com.example.l1.database.EvenimentMiscare;
import com.example.l1.database.PasSecventa;
import com.example.l1.database.SecventaSalvata;
import com.example.l1.util.SingleLiveEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainViewModel extends AndroidViewModel {

    // --- CONSTANTE BLUETOOTH ---
    private static final UUID SERVICE_UUID_CMD = UUID.fromString("0000180A-0000-1000-8000-00805F9B34FB");
    private static final UUID CHAR_UUID_CMD = UUID.fromString("0000180B-0000-1000-8000-00805F9B34FB");
    private static final UUID SERVICE_UUID_FEEDBACK = UUID.fromString("0000180C-0000-1000-8000-00805F9B34FB");
    private static final UUID CHAR_UUID_FEEDBACK = UUID.fromString("0000180D-0000-1000-8000-00805F9B34FB");
    private static final UUID CLIENT_CHARACTERISTIC_CONFIG_UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");

    public static final String CMD_BASE_LEFT = "BASE_LEFT";
    public static final String CMD_BASE_RIGHT = "BASE_RIGHT";
    public static final String CMD_ARM_UP = "ARM_UP";
    public static final String CMD_ARM_DOWN = "ARM_DOWN";
    public static final String CMD_RESET = "RESET";
    public static final String CMD_STOP = "STOP";

    // --- VARIABILE BLUETOOTH ---
    private BluetoothAdapter bluetoothAdapter;
    private BluetoothGatt bluetoothGatt;
    private BluetoothGattCharacteristic txCharacteristic;

    private BluetoothLeScanner bluetoothLeScanner;
    private boolean isScanning = false;
    private Handler scanHandler = new Handler(Looper.getMainLooper());
    private static final long SCAN_PERIOD = 5000;
    private ArrayList<BluetoothDevice> discoveredDevicesList = new ArrayList<>();

    private final SingleLiveEvent<List<BluetoothDevice>> _scanCompleteEvent = new SingleLiveEvent<>();
    public LiveData<List<BluetoothDevice>> getScanCompleteEvent() { return _scanCompleteEvent; }

    public final SingleLiveEvent<BluetoothDevice> scanResults = new SingleLiveEvent<>();

    // --- BAZA DE DATE ---
    private AppDao appDao;
    private ExecutorService executorService;
    public LiveData<List<SecventaSalvata>> toateSecventeleSalvate;

    // --- LIVE DATA UI ---
    private final MutableLiveData<Boolean> _isConnected = new MutableLiveData<>(false);
    public LiveData<Boolean> isConnected = _isConnected;

    // Magnet (Folosim asta și pentru bulina roșie)
    private final MutableLiveData<Boolean> _isMagnetOn = new MutableLiveData<>(false);
    public LiveData<Boolean> isMagnetOn = _isMagnetOn;

    // --- METODA CARE LIPSEA ---
    public LiveData<Boolean> getMagnetState() { return _isMagnetOn; }
    // --------------------------

    public final MutableLiveData<Boolean> isBeltRunning = new MutableLiveData<>(false);

    // --- SENZOR (LOGICA ACTUALIZATA) ---
    public final MutableLiveData<Boolean> isSensorModeActive = new MutableLiveData<>(false);
    private boolean isWaitingForSensorSignal = false;
    private boolean lastSensorStateFromRobot = false; // false = liber, true = detectat

    private final MutableLiveData<Integer> _currentBaza = new MutableLiveData<>(90);
    public LiveData<Integer> currentBaza = _currentBaza;

    private final MutableLiveData<Integer> _currentBrat = new MutableLiveData<>(90);
    public LiveData<Integer> currentBrat = _currentBrat;

    private final MutableLiveData<Integer> _currentSpeed = new MutableLiveData<>(5);
    public LiveData<Integer> currentSpeed = _currentSpeed;

    private final MutableLiveData<String> _statusText = new MutableLiveData<>("Deconectat");
    public LiveData<String> statusText = _statusText;

    private final MutableLiveData<Boolean> _isPlaying = new MutableLiveData<>(false);
    public LiveData<Boolean> isPlayingLD = _isPlaying;

    private final MutableLiveData<Integer> _playingSequenceId = new MutableLiveData<>(-1);
    public LiveData<Integer> playingSequenceId = _playingSequenceId;

    public MutableLiveData<ArrayList<String>> stepLogList = new MutableLiveData<>(new ArrayList<>());
    public MutableLiveData<List<String>> secventaCurentaDisplay = new MutableLiveData<>(new ArrayList<>());

    private ArrayList<PasSecventa> manualSequence = new ArrayList<>();
    private ArrayList<PasSecventa> activeSequenceSteps = new ArrayList<>();
    private String activeSequenceName = null;
    private long loopPauseMs = 0;
    private boolean isLoopEnabled = false;

    private Handler sequenceHandler = new Handler(Looper.getMainLooper());
    private boolean isPlaying = false;
    private int currentStepIndex = 0;
    private static final long COMMAND_DELAY_MS = 150;
    private int targetBaza;
    private int targetBrat;
    private boolean isWaitingForMovement = false;


    private final BroadcastReceiver bluetoothStateReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            final String action = intent.getAction();
            if (action != null && action.equals(BluetoothAdapter.ACTION_STATE_CHANGED)) {
                final int state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR);
                if (state == BluetoothAdapter.STATE_OFF || state == BluetoothAdapter.STATE_TURNING_OFF) {
                    forceDisconnect();
                }
            }
        }
    };

    public MainViewModel(@NonNull Application application) {
        super(application);
        appDao = AppDatabase.getDatabase(application).appDao();
        executorService = Executors.newSingleThreadExecutor();
        toateSecventeleSalvate = appDao.getToateSecventele();

        BluetoothManager bluetoothManager = (BluetoothManager) application.getSystemService(Context.BLUETOOTH_SERVICE);
        if (bluetoothManager != null) {
            bluetoothAdapter = bluetoothManager.getAdapter();
            if (bluetoothAdapter != null) {
                bluetoothLeScanner = bluetoothAdapter.getBluetoothLeScanner();
            }
        }

        IntentFilter filter = new IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED);
        application.registerReceiver(bluetoothStateReceiver, filter);
    }

    public void toggleSensorMode() {
        boolean current = isSensorModeActive.getValue() != null ? isSensorModeActive.getValue() : false;
        boolean newState = !current;
        isSensorModeActive.setValue(newState);

        if (!newState && isWaitingForSensorSignal) {
            isWaitingForSensorSignal = false;
            _statusText.setValue("Senzor oprit manual. Continuare Loop...");

            new Handler(Looper.getMainLooper()).post(() -> {
                currentStepIndex = 0;
                executeNextStep();
            });
        }
    }

    public void addStep() {
        int baza = _currentBaza.getValue() != null ? _currentBaza.getValue() : 90;
        int brat = _currentBrat.getValue() != null ? _currentBrat.getValue() : 90;
        int viteza = 1;
        boolean magnet = _isMagnetOn.getValue() != null && _isMagnetOn.getValue();
        long delayDupaPas = 1000;
        PasSecventa pas = new PasSecventa(baza, brat, viteza, magnet, delayDupaPas);

        manualSequence.add(pas);
        updateSequenceDisplay();
        Toast.makeText(getApplication(), "Pas adăugat (" + manualSequence.size() + ")", Toast.LENGTH_SHORT).show();
    }

    public void adaugaPasCurentLaSecventa() {
        addStep();
    }

    public void stergeSecventaCurenta() {
        clearCurrentSequence();
        Toast.makeText(getApplication(), "Secvență ștearsă", Toast.LENGTH_SHORT).show();
    }

    public void togglePlaySequence() {
        if (isPlaying) {
            stopSequence();
        }
    }

    private void updateSequenceDisplay() {
        List<String> displayList = new ArrayList<>();
        for (int i = 0; i < manualSequence.size(); i++) {
            PasSecventa p = manualSequence.get(i);
            displayList.add("Pas " + (i + 1) + ": B" + p.baza + " A" + p.brat + (p.magnetOn ? " [Mag]" : ""));
        }
        secventaCurentaDisplay.postValue(displayList);
        stepLogList.postValue((ArrayList<String>) displayList);
    }

    public void salveazaSecventaCurenta(String nume, String descriere) {
        if (nume.isEmpty()) { Toast.makeText(getApplication(), "Numele nu poate fi gol", Toast.LENGTH_SHORT).show(); return; }
        if (manualSequence.isEmpty()) { Toast.makeText(getApplication(), "Secvența este goală", Toast.LENGTH_SHORT).show(); return; }

        executorService.execute(() -> {
            SecventaSalvata existing = appDao.getSecventaDupaNume(nume);
            if (existing != null) {
                new Handler(Looper.getMainLooper()).post(() -> {
                    Toast.makeText(getApplication(), "O secvență cu acest nume există deja!", Toast.LENGTH_SHORT).show();
                });
                return;
            }
            ArrayList<PasSecventa> copieSecventa = new ArrayList<>(manualSequence);
            SecventaSalvata secventaNoua = new SecventaSalvata(nume, descriere, copieSecventa);
            appDao.salveazaSecventa(secventaNoua);

            new Handler(Looper.getMainLooper()).post(() -> {
                Toast.makeText(getApplication(), "Secvența '" + nume + "' salvată!", Toast.LENGTH_SHORT).show();
                clearCurrentSequence();
            });
        });
    }

    public void stergeSecventa(SecventaSalvata secventa) {
        executorService.execute(() -> {
            String numeVechi = secventa.numeSecventa;
            String numeNou = numeVechi + " (vechi)";
            appDao.redenumesteEvenimenteLog(numeVechi, numeNou);
            appDao.stergeSecventa(secventa);
        });
    }

    public void ruleazaSecventa(SecventaSalvata secventa, int viteza, int pauzaSecunde, boolean loop) {
        Integer currentId = _playingSequenceId.getValue();
        if (isPlaying && currentId != null && currentId == secventa.id) {
            stopSequence();
        } else {
            if (isPlaying) stopSequence();
            activeSequenceSteps = new ArrayList<>();
            for (PasSecventa pas : secventa.pasi) {
                activeSequenceSteps.add(new PasSecventa(pas.baza, pas.brat, viteza, pas.magnetOn, pas.delayDupaPas));
            }
            _playingSequenceId.setValue(secventa.id);
            activeSequenceName = secventa.numeSecventa;

            this.loopPauseMs = pauzaSecunde * 1000L;
            this.isLoopEnabled = loop;

            // NOU: Setăm și trimitem viteza la robot!
            _currentSpeed.postValue(viteza);
            sendCommand("SPEED:" + viteza, false);

            startSequence();
            logEvent("SECVENTA_START", activeSequenceName);
        }
    }

    public void ruleazaSecventaManuala(int viteza, int pauzaSecunde, boolean loop) {
        if (manualSequence.isEmpty()) {
            Toast.makeText(getApplication(), "Niciun pas de redat!", Toast.LENGTH_SHORT).show();
            return;
        }
        if (isPlaying) stopSequence();
        activeSequenceSteps = new ArrayList<>(manualSequence);
        for(PasSecventa pas : activeSequenceSteps) {
            pas.viteza = viteza;
        }

        // NOU: Setăm și trimitem viteza la robot!
        _currentSpeed.setValue(viteza);
        sendCommand("SPEED:" + viteza, false);

        _playingSequenceId.setValue(-2);
        activeSequenceName = "Manuală";
        this.loopPauseMs = pauzaSecunde * 1000L;
        this.isLoopEnabled = loop;

        startSequence();
        logEvent("SECVENTA_START", activeSequenceName);
    }

    public void clearCurrentSequence() {
        if (isPlaying) stopSequence();
        manualSequence.clear();
        activeSequenceSteps.clear();
        currentStepIndex = 0;
        updateSequenceDisplay();
    }

    private void startSequence() {
        if (activeSequenceSteps.isEmpty()) {
            Toast.makeText(getApplication(), "Niciun pas de redat!", Toast.LENGTH_SHORT).show();
            _playingSequenceId.setValue(-1);
            activeSequenceName = null;
            return;
        }
        isPlaying = true;
        _isPlaying.setValue(true);
        currentStepIndex = 0;
        executeNextStep();
        _statusText.postValue("Secvență pornita.");
    }

    public void stopSequence() {
        isPlaying = false;
        _isPlaying.postValue(false);
        _playingSequenceId.postValue(-1);
        isWaitingForMovement = false;
        isWaitingForSensorSignal = false;
        sequenceHandler.removeCallbacksAndMessages(null);
        activeSequenceSteps.clear();
        logEvent("SECVENTA_STOP", activeSequenceName);
        activeSequenceName = null;
        sendCommand(MainViewModel.CMD_STOP, true);
        _statusText.postValue("Secvență oprită.");
    }

    private void executeNextStep() {
        if (!isPlaying) return;

        if (currentStepIndex >= activeSequenceSteps.size()) {
            logEvent("SECVENTA_COMPLETED", activeSequenceName);

            if (isLoopEnabled) {
                if (Boolean.TRUE.equals(isSensorModeActive.getValue())) {
                    isWaitingForSensorSignal = true;
                    _statusText.postValue("Aștept senzor...");
                    return;
                }
                else {
                    long waitTime = (loopPauseMs > 0) ? loopPauseMs : 50;
                    sequenceHandler.postDelayed(() -> {
                        currentStepIndex = 0;
                        executeNextStep();
                    }, waitTime);
                    return;
                }
            } else {
                stopSequence();
                return;
            }
        }

        PasSecventa pasCurent = activeSequenceSteps.get(currentStepIndex);

        String cmdMagnet = pasCurent.getComandaMagnet();
        sendCommand(cmdMagnet, false);

        if (cmdMagnet.equals("MAGNET:1")) {
            _isMagnetOn.postValue(true);
        } else {
            _isMagnetOn.postValue(false);
        }

        sequenceHandler.postDelayed(this::executeGotoStep, COMMAND_DELAY_MS);
    }

    private void executeGotoStep() {
        if (!isPlaying) return;
        if (activeSequenceSteps.isEmpty()) { stopSequence(); return; }

        PasSecventa pasCurent = activeSequenceSteps.get(currentStepIndex);
        targetBaza = pasCurent.baza;
        targetBrat = pasCurent.brat;

        int bazaActuala = _currentBaza.getValue() != null ? _currentBaza.getValue() : -1;
        int bratActual = _currentBrat.getValue() != null ? _currentBrat.getValue() : -1;

        // MODIFICAT: Toleranță mărită la 5 grade!
        boolean bazaAjunsa = Math.abs(bazaActuala - targetBaza) <= 5;
        boolean bratAjunsa = Math.abs(bratActual - targetBrat) <= 5;

        if (bazaAjunsa && bratAjunsa) {
            isWaitingForMovement = false;
            long delayDupaPas = activeSequenceSteps.get(currentStepIndex).delayDupaPas;
            currentStepIndex++;
            sequenceHandler.postDelayed(MainViewModel.this::executeNextStep, delayDupaPas);
            return;
        }

        isWaitingForMovement = true;
        sendCommand(pasCurent.getComandaGOTO(), false);
    }

    public void setSpeed(int speed) {
        _currentSpeed.setValue(speed);
        sendCommand("SPEED:" + speed, false);
    }

    public void toggleMagnet() {
        boolean eraPornit = _isMagnetOn.getValue() != null && _isMagnetOn.getValue();
        if (eraPornit) {
            sendCommand("MAGNET:0", true);
            _isMagnetOn.setValue(false);
        } else {
            sendCommand("MAGNET:1", true);
            _isMagnetOn.setValue(true);
        }
    }

    public void toggleBanda() {
        boolean isRunning = isBeltRunning.getValue() != null && isBeltRunning.getValue();
        if (isRunning) {
            sendCommand("BANDA:0", true);
            isBeltRunning.setValue(false);
        } else {
            sendCommand("BANDA:1", true);
            isBeltRunning.setValue(true);
        }
    }

    @SuppressLint("MissingPermission")
    public void startScan() {
        if (isScanning) return;
        if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled() || bluetoothLeScanner == null) {
            if (bluetoothAdapter != null && bluetoothAdapter.isEnabled()) {
                bluetoothLeScanner = bluetoothAdapter.getBluetoothLeScanner();
            } else {
                _statusText.setValue("Bluetooth este oprit!");
                return;
            }
        }
        if (bluetoothLeScanner == null) return;

        _statusText.setValue("Se scanează...");
        isScanning = true;
        discoveredDevicesList.clear();
        List<ScanFilter> filters = new ArrayList<>();
        ScanSettings settings = new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build();
        scanHandler.postDelayed(scanTimeoutRunnable, SCAN_PERIOD);
        bluetoothLeScanner.startScan(filters, settings, scanCallback);
    }

    public void scanLeDevice() {
        startScan();
    }

    private final Runnable scanTimeoutRunnable = () -> {
        if (isScanning) {
            _statusText.postValue("Scanare finalizată.");
            stopScan();
            _scanCompleteEvent.postValue(discoveredDevicesList);
        }
    };

    @SuppressLint("MissingPermission")
    public void stopScan() {
        if (isScanning && bluetoothLeScanner != null && bluetoothAdapter.isEnabled()) {
            bluetoothLeScanner.stopScan(scanCallback);
        }
        isScanning = false;
        scanHandler.removeCallbacks(scanTimeoutRunnable);
    }

    @SuppressLint("MissingPermission")
    private final ScanCallback scanCallback = new ScanCallback() {
        @Override
        public void onScanResult(int callbackType, ScanResult result) {
            super.onScanResult(callbackType, result);
            BluetoothDevice device = result.getDevice();
            if (!discoveredDevicesList.contains(device)) {
                if (device.getName() != null && !device.getName().isEmpty()) {
                    discoveredDevicesList.add(device);
                    scanResults.postValue(device);
                }
            }
        }
        @Override
        public void onScanFailed(int errorCode) {
            super.onScanFailed(errorCode);
            _statusText.postValue("Eroare la scanare: " + errorCode);
            isScanning = false;
        }
    };

    @SuppressLint("MissingPermission")
    public void connectToDevice(BluetoothDevice device) {
        stopScan();
        _statusText.setValue("Se conectează...");
        if (bluetoothGatt != null) bluetoothGatt.close();
        bluetoothGatt = device.connectGatt(getApplication(), false, gattCallback);
    }

    public void disconnect() {
        disconnectFromDevice();
    }

    @SuppressLint("MissingPermission")
    public void disconnectFromDevice() {
        // 1. Verificăm și oprim secvența dacă rulează
        if (Boolean.TRUE.equals(isPlayingLD.getValue())) {
            stopSequence();
        }

        // 2. Închidem conexiunea Bluetooth
        if (bluetoothGatt != null) {
            bluetoothGatt.disconnect();
            bluetoothGatt.close();
            bluetoothGatt = null;
        }

        // 3. Actualizăm starea
        _isConnected.setValue(false);
        _statusText.setValue("Deconectat.");

        // 4. Resetăm și stările vizuale
        _isMagnetOn.setValue(false);
        isBeltRunning.setValue(false);
        isSensorModeActive.setValue(false);
    }

    private void forceDisconnect() {
        if (isPlaying) stopSequence();
        bluetoothGatt = null;
        updateUIState(false);
    }

    @SuppressLint("MissingPermission")
    private final BluetoothGattCallback gattCallback = new BluetoothGattCallback() {
        @Override
        public void onConnectionStateChange(BluetoothGatt gatt, int status, int newState) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                _statusText.postValue("Conectat. Se descoperă servicii...");
                bluetoothGatt.discoverServices();
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                if (isPlaying) {
                    stopSequence();
                }
                updateUIState(false);
            }
        }
        @Override
        public void onServicesDiscovered(BluetoothGatt gatt, int status) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                BluetoothGattService cmdService = gatt.getService(SERVICE_UUID_CMD);
                BluetoothGattService feedbackService = gatt.getService(SERVICE_UUID_FEEDBACK);
                if (cmdService != null && feedbackService != null) {
                    txCharacteristic = cmdService.getCharacteristic(CHAR_UUID_CMD);
                    BluetoothGattCharacteristic rxCharacteristic = feedbackService.getCharacteristic(CHAR_UUID_FEEDBACK);
                    if (txCharacteristic != null && rxCharacteristic != null) {
                        subscribeToFeedback(rxCharacteristic);
                    } else { disconnectFromDevice(); }
                } else { disconnectFromDevice(); }
            } else { disconnectFromDevice(); }
        }

        @Override
        public void onCharacteristicChanged(BluetoothGatt gatt, BluetoothGattCharacteristic characteristic) {
            if (CHAR_UUID_FEEDBACK.equals(characteristic.getUuid())) {
                String feedback = new String(characteristic.getValue());
                try {
                    String[] parts = feedback.split(",");

                    String baseAngleStr = parts[0].split(":")[1].trim();
                    String armAngleStr = parts[1].split(":")[1].trim();
                    int baza = Integer.parseInt(baseAngleStr);
                    int brat = Integer.parseInt(armAngleStr);
                    _currentBaza.postValue(baza);
                    _currentBrat.postValue(brat);

                    if (parts.length >= 3) {
                        String sensorStr = parts[2].split(":")[1].trim();
                        boolean sensorDetected = Integer.parseInt(sensorStr) == 1;

                        if (isWaitingForSensorSignal && sensorDetected && !lastSensorStateFromRobot) {

                            isWaitingForSensorSignal = false;
                            _statusText.postValue("Senzor activat! Pornire...");

                            new Handler(Looper.getMainLooper()).post(() -> {
                                currentStepIndex = 0;
                                executeNextStep();
                            });
                        }
                        lastSensorStateFromRobot = sensorDetected;
                    }

                    if (isPlaying && isWaitingForMovement) {
                        // MODIFICAT: Toleranță mărită la 5 grade
                        boolean bazaAjunsa = Math.abs(baza - targetBaza) <= 5;
                        boolean bratAjunsa = Math.abs(brat - targetBrat) <= 5;
                        if (bazaAjunsa && bratAjunsa) {
                            isWaitingForMovement = false;
                            long delayDupaPas = activeSequenceSteps.get(currentStepIndex).delayDupaPas;
                            currentStepIndex++;
                            sequenceHandler.postDelayed(MainViewModel.this::executeNextStep, delayDupaPas);
                        }
                    }
                } catch (Exception e) { /* ... */ }
            }
        }
    };

    @SuppressLint("MissingPermission")
    private void subscribeToFeedback(BluetoothGattCharacteristic characteristic) {
        bluetoothGatt.setCharacteristicNotification(characteristic, true);
        BluetoothGattDescriptor descriptor = characteristic.getDescriptor(CLIENT_CHARACTERISTIC_CONFIG_UUID);
        if (descriptor != null) {
            descriptor.setValue(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE);
            bluetoothGatt.writeDescriptor(descriptor);
        }
        updateUIState(true);
        setSpeed(5);
    }

    private void updateUIState(boolean connected) {
        _isConnected.postValue(connected);
        if (!connected) {
            _statusText.postValue("Deconectat");
            _currentBaza.postValue(90);
            _currentBrat.postValue(90);
            _isMagnetOn.postValue(false);
            isBeltRunning.postValue(false);
            isSensorModeActive.postValue(false);
        } else {
            _statusText.postValue("Conectat");
        }
    }

    private void logEvent(String tipEveniment, String numeSecventaAsociata) {
        executorService.execute(() -> {
            appDao.adaugaEveniment(new EvenimentMiscare(System.currentTimeMillis(), tipEveniment, numeSecventaAsociata));
        });
    }

    @SuppressLint("MissingPermission")
    public void sendCommand(String command, boolean log) {
        if (txCharacteristic == null || bluetoothGatt == null || _isConnected.getValue() == null || !_isConnected.getValue()) {
            return;
        }
        try {
            txCharacteristic.setValue(command);
            txCharacteristic.setWriteType(BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT);
            bluetoothGatt.writeCharacteristic(txCharacteristic);

            if (log) {
                logEvent(command, null);
            }
        } catch (Exception e) { /* ... */ }
    }

    public LiveData<List<com.example.l1.database.StatsBySequence>> getLiveStats(long start, long end) {
        return appDao.getStatisticiSecventeLive(start, end);
    }

    public List<com.example.l1.database.StatsBySequence> getStatsForExport(long start, long end) {
        return appDao.getStatisticiSecvente(start, end);
    }

    @SuppressLint("MissingPermission")
    @Override
    protected void onCleared() {
        super.onCleared();
        getApplication().unregisterReceiver(bluetoothStateReceiver);

        stopScan();
        if (isPlaying) stopSequence();
        if (bluetoothGatt != null) {
            bluetoothGatt.close();
            bluetoothGatt = null;
        }
        executorService.shutdown();
    }

    //sterge pas din list view
    public void removeStep(int position) {
        // Verificăm dacă poziția este validă în lista manualSequence
        if (position >= 0 && position < manualSequence.size()) {

            // 1. Ștergem pasul fizic din lista de comenzi
            manualSequence.remove(position);

            // 2. Actualizăm interfața grafică
            // Această funcție (deja existentă la tine) va regenera textul pentru toți pașii rămași
            updateSequenceDisplay();

            Toast.makeText(getApplication(), "Pas șters", Toast.LENGTH_SHORT).show();
        }
    }
    // --- UPDATE SECVENȚĂ partea editare secvente salvate---
    // --- UPDATE SECVENȚĂ + ACTUALIZARE ISTORIC ---
    public void updateSecventa(SecventaSalvata secventaNoua, String numeVechi) {
        executorService.execute(() -> {
            // 1. Actualizăm definiția secvenței (nume, pași, descriere)
            appDao.update(secventaNoua);

            // 2. Dacă numele s-a schimbat, actualizăm și istoricul (jurnalul)
            // ca să nu pierdem statisticile vechi
            if (!secventaNoua.numeSecventa.equals(numeVechi)) {
                appDao.redenumesteEvenimenteLog(numeVechi, secventaNoua.numeSecventa);
            }
        });
    }
    public LiveData<List<SecventaSalvata>> getSavedSequences() {
        return appDao.getToateSecventele();
    }
}