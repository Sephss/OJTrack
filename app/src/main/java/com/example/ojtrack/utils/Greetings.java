package com.example.ojtrack.utils;

import java.util.Random;

public class Greetings {

    private static final String[] ALL = {
            "Hello, intern!", "Good to see you!", "Ready to learn?", "Let's get to work!",
            "Welcome back!", "Hours add up!", "Make today count!", "Time to shine!",
            "Keep it going!", "You've got this!",

            "Learn something new!", "Let's log some hours!", "Rise and grind!",
            "Small steps count!", "Show up, level up!", "Stay curious!",
            "Progress looks good!", "Hey there, trainee!", "Glad you're here!",
            "Let's crush today!",

            "One day at a time!", "Keep building!", "Hello, future pro!",
            "Ready, set, learn!", "Great things ahead!", "Your hours matter!",
            "One task at a time!", "Welcome aboard!", "Let's make it count!",
            "Learning mode: on!",

            "Consistency wins!", "Proud of your effort!", "Another step forward!",
            "Make it a good one!", "Hello, go-getter!", "Keep showing up!",
            "Skills loading...", "Let's do this!", "Fresh day, fresh start!",
            "Nice to see you!",

            "Good vibes only!", "Hustle with heart!", "Ready to contribute?",
            "Stay sharp today!", "Hours in, growth up!", "You're doing great!",
            "Hey, hard worker!", "Learn. Log. Repeat.", "Let's get started!",
            "Keep that momentum!"
    };

    private static final Random RANDOM = new Random();
    private static int last = -1;

    /** Random greeting, never the same one twice in a row. */
    public static String random() {
        int i;
        do {
            i = RANDOM.nextInt(ALL.length);
        } while (i == last && ALL.length > 1);
        last = i;
        return ALL[i];
    }
}