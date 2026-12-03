# Smart Expense & Budget Tracker App

## Project Overview

Smart Expense & Budget Tracker is an Android
mobile application designed to help users manage
their income, expenses, and monthly budgets.

The application uses Firebase Authentication
and Cloud Firestore for user authentication
and cloud-based data storage.

## Features

- User registration and login
- User logout
- Income and expense management
- Daily financial summary
- Total balance calculation
- Custom expense categories
- Monthly budget management
- Budget exceeded warnings
- Category-wise spending graphs
- Transaction history
- Transaction deletion
- Cloud data synchronization
- User-specific data storage

## Technologies Used

- Android Studio
- Java
- XML
- Kotlin DSL
- Firebase Authentication
- Cloud Firestore
- Git and GitHub

## System Requirements

- Android Studio
- Minimum Android SDK: API 26
- Compile SDK: API 36
- Target SDK: API 36
- Internet connection

## Firebase Configuration

1. Create a Firebase project.
2. Register an Android application using:

   com.example.smartexpensebudgettracker

3. Enable Email/Password Authentication.
4. Create a Cloud Firestore database.
5. Configure user-specific Firestore security rules.
6. Download the google-services.json file.
7. Place the file inside the app directory.

The google-services.json file is excluded
from this repository by design.

## Installation

1. Clone or download this repository.
2. Open the project using Android Studio.
3. Complete the Firebase configuration.
4. Synchronize the Gradle files.
5. Run the application using an Android
   emulator or physical Android device.

## Data Security

Firebase Authentication identifies each user.
Financial records are stored under individual
user IDs in Cloud Firestore.

## Project Purpose

This application was developed as an academic
mobile application development project.