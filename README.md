# Automatic Cat Feeder

This repository contains the code for an automated, IoT-based cat feeder. The project consists of two main components: an ESP32-based hardware controller and an Android companion application. Both components communicate and stay in sync using Firebase Realtime Database.

## Project Structure

* `/CatFeederArduino`: Contains the C++ sketch for the ESP32 microcontroller.
* `/app` (and root Gradle files): The Android application source code for remote control and scheduling.

## Hardware Component (ESP32)

The physical feeder is driven by an ESP32. It connects to Wi-Fi, syncs with an NTP server to keep accurate time, and checks Firebase for feeding instructions.

**Features:**
* **Scheduled Dispensing:** Triggers a servo motor to dispense food at two user-defined times.
* **Manual Override:** Can be triggered on demand by updating a status flag in Firebase.
* **Verification:** Uses an ultrasonic sensor to detect the physical movement of food dropping, confirming a successful feed back to the database.

### Pinout
* Servo Motor: Pin 26
* Ultrasonic Sensor: Trigger Pin 12, Echo Pin 14

### Running the Arduino Code
1. Open the `CatFeederArduino` folder.
2. Duplicate the `secrets.h.example` file and rename the copy to `secrets.h`.
3. Add your local Wi-Fi credentials and Firebase URL into `secrets.h`.
4. Flash the code to your ESP32 using the Arduino IDE. 

*(Note: You will need the `ESP32Firebase`, `ESP32Servo`, and `NTPClient` libraries installed in your Arduino IDE environment.)*

## Android Application

The Android app serves as the user interface to interact with the Firebase database. Through the app, you can:
* Set the daily feeding times.
* Trigger a manual feed.
* Check if the last feeding was successful based on the ultrasonic sensor feedback.

To work on the app, open the root directory in Android Studio and sync the Gradle project.
