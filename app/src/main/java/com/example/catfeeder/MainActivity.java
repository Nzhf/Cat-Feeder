package com.example.catfeeder;

import android.annotation.SuppressLint;
import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.AsyncTask;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.TimePicker;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.google.firebase.FirebaseApp;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;


public class MainActivity extends AppCompatActivity {

    private DatabaseReference servoStatusRef;
    private DatabaseReference activationTimeRef;
    private DatabaseReference foodDispensedRef;
    private int activationHour = 0;  // Variable to store the activation hour
    private int activationMinute = 0;  // Variable to store the activation minute
    private TextView selectedTimeTextView;  // TextView to display the selected time
    private TextView selectedTimeTextView1;
    private TextView selectedTimeTextView2;
    private TextView foodDispensedTextView;


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        scheduleNotificationService(this);

        FirebaseApp.initializeApp(this);

        // Initialize Firebase Realtime Database references
        servoStatusRef = FirebaseDatabase.getInstance().getReference().child("servoStatus");
        activationTimeRef = FirebaseDatabase.getInstance().getReference().child("activationTime");
        foodDispensedRef = FirebaseDatabase.getInstance().getReference().child("foodDispensed");

        // Initialize the TextViews

        selectedTimeTextView1 = findViewById(R.id.selectedTimeTextView1);
        selectedTimeTextView2 = findViewById(R.id.selectedTimeTextView2);
        foodDispensedTextView = findViewById(R.id.foodDispensedTextView);

        // Set up ValueEventListener to retrieve activation time from Firebase
        activationTimeRef.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                for (DataSnapshot childSnapshot : snapshot.getChildren()) {
                    String activationTime = childSnapshot.getValue(String.class);
                    if (activationTime != null && !activationTime.isEmpty()) {
                        // Split the activation time into hours and minutes
                        String[] timeParts = activationTime.split(":");
                        if (timeParts.length == 2) {
                            activationHour = Integer.parseInt(timeParts[0]);
                            activationMinute = Integer.parseInt(timeParts[1]);

                            // Update the TextView with the retrieved activation time
                            updateSelectedTimeTextView(getTextViewByChild(childSnapshot.getKey()), activationTime);
                        }
                    }
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                // Handle onCancelled event if needed
            }
        });

        foodDispensedRef.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                // Get the value of foodDispensed from the snapshot
                int foodDispensed = snapshot.getValue(Integer.class);

                // Update the TextView based on the foodDispensed value
                updateFoodDispensedTextView(foodDispensed);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                // Handle onCancelled event if needed
            }
        });

        Button moveServoButton = findViewById(R.id.moveServoButton);
        moveServoButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // Move the servo to 90 degrees (you can change the angle as needed)
                moveServo(180);

                // Update servo status in Firebase
                servoStatusRef.setValue(1);
            }
        });

        Button setTimeButton1 = findViewById(R.id.setTimeButton1);
        setTimeButton1.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // Show a time picker dialog for the first time
                showTimePickerDialog(activationTimeRef.child("time1"), selectedTimeTextView1);
            }
        });

        Button setTimeButton2 = findViewById(R.id.setTimeButton2);
        setTimeButton2.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // Show a time picker dialog for the second time
                showTimePickerDialog(activationTimeRef.child("time2"), selectedTimeTextView2);
            }
        });
    }

    private TextView getTextViewByChild(String childKey) {
        switch (childKey) {
            case "time1":
                return selectedTimeTextView1;
            case "time2":
                return selectedTimeTextView2;
            default:
                return selectedTimeTextView;
        }
    }

    private void updateFoodDispensedTextView(int foodDispensed) {
        // Update the TextView based on the foodDispensed value
        if (foodDispensed == 1) {
            foodDispensedTextView.setText("FOOD DISPENSED");
            foodDispensedTextView.setTextColor(getResources().getColor(android.R.color.holo_green_dark));  // Set color to green

            // Show notification for food dispensed
            showFoodDispensedNotification();
        } else {
            foodDispensedTextView.setText("FOOD READY");
            foodDispensedTextView.setTextColor(getResources().getColor(android.R.color.holo_red_dark));  // Set color to red
        }
    }

    private void scheduleNotificationService(Context context) {
        AlarmManager alarmManager = (AlarmManager) getSystemService(ALARM_SERVICE);
        Intent intent = new Intent(context, NotificationService.class);
        PendingIntent pendingIntent = PendingIntent.getService(context, 0, intent, PendingIntent.FLAG_IMMUTABLE);

        // Set triggerAtMillis to the current time for immediate execution
        long triggerAtMillis = System.currentTimeMillis();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent);
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
            alarmManager.setExact(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent);
        } else {
            alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent);
        }
    }

    private void showFoodDispensedNotification() {
        // Create a notification for food dispensed
        String channelId = "FoodDispensedChannelId";
        String channelName = "FoodDispensedChannel";

        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, channelId)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("Food Dispensed")
                .setContentText("Your cat's food has been dispensed!")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true);

        NotificationManagerCompat notificationManager = NotificationManagerCompat.from(this);

        // Create the notification channel (for Android 8.0 and higher)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(channelId, channelName,
                    NotificationManager.IMPORTANCE_HIGH);
            notificationManager.createNotificationChannel(channel);
        }

        // Show the notification
        if (ActivityCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            // TODO: Consider calling
            //    ActivityCompat#requestPermissions
            // here to request the missing permissions, and then overriding
            //   public void onRequestPermissionsResult(int requestCode, String[] permissions,
            //                                          int[] grantResults)
            // to handle the case where the user grants the permission. See the documentation
            // for ActivityCompat#requestPermissions for more details.
            return;
        }
        notificationManager.notify(3, builder.build());
    }

    private void showTimePickerDialog(final DatabaseReference childRef, final TextView textView) {
        final Calendar calendar = Calendar.getInstance();
        int currentHour = calendar.get(Calendar.HOUR_OF_DAY);
        int currentMinute = calendar.get(Calendar.MINUTE);

        TimePickerDialog timePickerDialog = new TimePickerDialog(
                this,
                new TimePickerDialog.OnTimeSetListener() {
                    @Override
                    public void onTimeSet(TimePicker view, int hourOfDay, int minute) {
                        // Set the selected time as the activation time
                        activationHour = hourOfDay;
                        activationMinute = minute;

                        // Format the selected time (hour and minute) and save it to Firebase
                        String selectedTime = String.format(Locale.getDefault(), "%02d:%02d", hourOfDay, minute);
                        childRef.setValue(selectedTime);

                        // Update the specified TextView to show the selected time
                        updateSelectedTimeTextView(textView, selectedTime);
                    }
                },
                currentHour,
                currentMinute,
                true
        );
        timePickerDialog.show();
    }

    private void updateSelectedTimeTextView(TextView textView, String activationTime) {
        // Format the selected time and update the TextView
        String selectedTime = String.format(Locale.getDefault(), "Feed Time: %s", activationTime);
        textView.setText(selectedTime);
    }

    @SuppressLint("StaticFieldLeak")
    private void moveServo(final int angle) {
        new AsyncTask<Void, Void, Void>() {
            @Override
            protected Void doInBackground(Void... voids) {
                try {
                    // Replace "http://esp32-ip-address/" with the actual IP address of your ESP32
                    URL url = new URL("http://10.3.12.246/moveServo?angle=" + angle + "&hour=" + activationHour);
                    HttpURLConnection urlConnection = (HttpURLConnection) url.openConnection();
                    try {
                        InputStream in = urlConnection.getInputStream();
                        // Process the response from the ESP32 if needed
                    } finally {
                        urlConnection.disconnect();
                    }
                } catch (IOException e) {
                    e.printStackTrace();
                }
                return null;
            }
        }.execute();}}