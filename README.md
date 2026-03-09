# Robotic-Arm-Controller
# 🤖 Bluetooth-Controlled Robotic Arm with Sequence Recording

## 📌 About The Project
This repository contains the software and firmware for a custom-built robotic arm and conveyor belt system, developed as my Bachelor's Thesis. The system is designed for automated object manipulation (pick-and-place) and is controlled entirely via a custom Android application over Bluetooth.

A key feature of this project is the ability to **record movement sequences, save them, and run them in a continuous loop**, simulating an industrial automated process. The app also features a statistics dashboard to monitor the robot's activity.

## 📺 Video Demonstration
https://youtu.be/MMYZfCSYk_Y

## 🛠️ Hardware Architecture
* **Microcontroller:** Wemos D1 R32 (ESP32-based logic board)
* **Actuators:** 2 x MG996R Servomotors for arm articulation
* **End-Effector:** Smart Electromagnet for object handling
* **Conveyor System:** DC Motor toggled via a Relay module, paired with a proximity/presence sensor.
* **Power Management:** Step-down converter for stable voltage distribution.
* **Communication:** Built-in Bluetooth (ESP32).

## 💻 Software Stack & Features
* **Firmware (C/C++):** Programmed via Arduino IDE. Handles Bluetooth serial communication, PWM signals for servos, sensor reading, and relay toggling.
* **Mobile App (Android Studio):** * 🕹️ **Manual Control:** Real-time manipulation of the arm and electromagnet.
  * 💾 **Sequence Recording:** Ability to record specific waypoints and save routines.
  * 🔁 **Loop Execution:** Playback of saved sequences for automated, repetitive tasks.
  * 📊 **Statistics:** Dashboard tracking the robot's operational data.
