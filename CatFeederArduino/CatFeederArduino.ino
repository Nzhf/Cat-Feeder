#include <ESP32Firebase.h>
#include <ESP32Servo.h>
#include <WiFi.h>
#include <NTPClient.h>
#include <WiFiUdp.h>
#include "secrets.h"

Servo myservo;

const char* ACTIVATION_TIME_PATH = "activationTime";
const char* SERVO_PATH = "servoStatus";
const char* FOOD_DISPENSED_PATH = "foodDispensed";  // Firebase path for tracking food dispensing
const char* DISTANCE_PATH = "distance";  // Firebase path for tracking distance

const int TRIGGER_PIN = 12;  // Replace with the actual pin number connected to the ultrasonic sensor's trigger pin
const int ECHO_PIN = 14;     // Replace with the actual pin number connected to the ultrasonic sensor's echo pin

WiFiUDP ntpUDP;
NTPClient timeClient(ntpUDP, "pool.ntp.org", 8 * 3600);  // Set the time zone offset in seconds (8 hours)

Firebase firebase(REFERENCE_URL);

bool servoActivated = false;  // Variable to track servo activation
bool foodDispensed = false;   // Variable to track food dispensing
unsigned long dispenseTime = 0;
unsigned long activationTimeMillis = 0;  // Variable to store the time when servoActivated became true

void setup() {
  Serial.begin(115200);

  // Connect to WiFi
  connectToWiFi();

  // Attach the servo to pin 26
  myservo.attach(26);

  // Initialize the NTP client
  timeClient.begin();
  timeClient.update();

  // Initialize the ultrasonic sensor
  pinMode(TRIGGER_PIN, OUTPUT);
  pinMode(ECHO_PIN, INPUT);
}

void connectToWiFi() {
  WiFi.mode(WIFI_STA);
  WiFi.disconnect();
  delay(1000);

  Serial.println();
  Serial.print("Connecting to: ");
  Serial.println(_SSID);
  WiFi.begin(_SSID, _PASSWORD);

  while (WiFi.status() != WL_CONNECTED) {
    delay(500);
    Serial.print("-");
  }

  Serial.println("");
  Serial.println("WiFi Connected");
  Serial.print("IP Address: ");
  Serial.print("http://");
  Serial.print(WiFi.localIP());
  Serial.println("/");
}

void controlServo(int state) {
  bool boolState = state != 0;
  if (boolState && !servoActivated) {
    myservo.write(90);
    delay(2000);
    myservo.write(180);
    delay(2000);
    Serial.println("Servo ON");
    detectFoodMovement();
    if (foodDispensed) {
      // Add data to Firebase indicating food dispensing
      firebase.setInt(FOOD_DISPENSED_PATH, 1);
      dispenseTime = millis();  // Record the time when food was dispensed
    }
    firebase.setInt(SERVO_PATH, 0);
    Serial.println("Updated servoStatus to 0");

    // Set the flag to indicate that the servo has been activated
    servoActivated = true;
    activationTimeMillis = millis();  // Record the time when servoActivated became true

  } else if (!boolState) {
    myservo.write(180);
    Serial.println("Servo OFF");
    servoActivated = false;  // Reset the flag when the servo is off
  }
}

String getCurrentTime() {
  timeClient.update();

  if (timeClient.getSeconds() < 10) {
    Serial.print("0");  // Add a leading zero for single-digit seconds
  }
  Serial.print(timeClient.getHours());
  Serial.print(":");
  if (timeClient.getMinutes() < 10) {
    Serial.print("0");  // Add a leading zero for single-digit minutes
  }
  Serial.print(timeClient.getMinutes());
  Serial.print(":");
  if (timeClient.getSeconds() < 10) {
    Serial.print("0");  // Add a leading zero for single-digit seconds
  }
  Serial.println(timeClient.getSeconds());

  // Format the time in 24-hour format with leading zeros
  char formattedTime[6]; // Assuming HH:MM format
  sprintf(formattedTime, "%02d:%02d", timeClient.getHours(), timeClient.getMinutes());

  return String(formattedTime);
}


void checkActivationTime() {
  String currentTime = getCurrentTime();

  Serial.print("Time: ");
  Serial.println(currentTime);

  // Retrieve activation times from Firebase
  String activationTime1 = firebase.getString(String(ACTIVATION_TIME_PATH) + "/time1");
  String activationTime2 = firebase.getString(String(ACTIVATION_TIME_PATH) + "/time2");

  Serial.print("Activation Time 1: ");
  Serial.println(activationTime1);
  Serial.print("Activation Time 2: ");
  Serial.println(activationTime2);

  // Check if it's time to activate the servo
  if ((currentTime.equals(activationTime1) || currentTime.equals(activationTime2)) && !servoActivated) {
    controlServo(1);  // Activate the servo
  }
}

float previousDistance = 0.0;  // Declare the variable to store the previous distance

float detectFoodMovement() {
  // Trigger the ultrasonic sensor
  digitalWrite(TRIGGER_PIN, LOW);
  delayMicroseconds(2);
  digitalWrite(TRIGGER_PIN, HIGH);
  delayMicroseconds(10);
  digitalWrite(TRIGGER_PIN, LOW);

  // Measure the pulse duration on the ECHO pin
  unsigned long pulseDuration = pulseIn(ECHO_PIN, HIGH);

  // Calculate the distance based on the speed of sound
  // and the round trip time of the ultrasonic pulse
  float distance = pulseDuration * 0.034 / 2;

  // You can adjust the threshold distance based on your setup
  // This threshold indicates when to consider food movement
  // float thresholdDistance = 10.0;

  // Print the distance to the serial monitor
  Serial.print("Distance: ");
  Serial.println(distance);

  // Check if the distance has changed significantly
  if (abs(distance - previousDistance) > 0.5) {
    firebase.setFloat(DISTANCE_PATH, distance);
    foodDispensed = true;
  }

  // Update the previous distance
  previousDistance = distance;

  return distance;
}

void loop() {
  // Attempt to connect to WiFi if not connected
  if (WiFi.status() != WL_CONNECTED) {
    connectToWiFi();
  }

  int servoState = firebase.getInt(SERVO_PATH);

  static int lastServoState = servoState;
  if (servoState != lastServoState) {
    controlServo(servoState);
    lastServoState = servoState;
  }

  Serial.println(foodDispensed);
  Serial.print("servoActivated: ");
  Serial.println(servoActivated);
  // Call the checkActivationTime function
  checkActivationTime();

  // Check if 60 seconds have passed since servoActivated became true
  if (servoActivated && (millis() - activationTimeMillis >= 60 * 1000)) {
    servoActivated = false;  // Reset servoActivated after 60 seconds
  }

  if (foodDispensed && (millis() - dispenseTime >= 10 * 1000)) {
    firebase.setInt(FOOD_DISPENSED_PATH, 0);  // Reset the foodDispensed flag in Firebase
    foodDispensed = false;  // Reset the local flag
  }

  delay(1000);  // Add a delay to avoid rapid updates
}
