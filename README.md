# ECHO — Because Every Sound Matters.


<p align="center">
  <strong>An accessible world starts with being aware of the sounds around us.</strong>
</p>

<p align="center">
  An Android accessibility application designed to help deaf and hard-of-hearing people stay aware of important environmental sounds through visual notifications and vibration alerts.
</p>

<p align="center">
  <img
    src="Echo%20Accessibility%20App%20Showcase.png"
    alt="Echo Accessibility App Showcase"
    width="100%"
  >
</p>



## About Echo

Echo is an accessibility-focused Android application that aims to make everyday environments more accessible for people with hearing difficulties.

By using sound detection technology, Echo identifies selected environmental sounds and transforms them into visual and vibration notifications, helping users become more aware of what's happening around them.

From doorbells and alarms to other important everyday sounds, Echo aims to provide a more accessible and personalized listening experience.

**Our mission is simple: make important sounds harder to miss.**

## Features

- **Sound Detection:** Detect selected environmental sounds using sound recognition technology.
- **Visual Notifications:** Display clear alerts when a selected sound is detected.
- **Vibration Alerts:** Notify users through device vibration.
- **Custom Sounds:** Allow users to add personalized sounds through recording or importing audio samples, where supported.
- **Sound Selection:** Choose which environmental sounds Echo should monitor.
- **Detection History:** Review previously detected sounds.
- **Background Monitoring:** Designed to support sound monitoring while users perform other activities, subject to Android background execution restrictions.
- **Bilingual Interface:** English and Arabic support, including right-to-left layouts.

*Feature availability depends on the current implementation and development stage.*

## Why Echo?

People with hearing difficulties may miss important environmental sounds that others notice automatically.

Traditional sound alerts are not always accessible to everyone. Echo aims to bridge this gap by transforming sound information into alternative forms of communication.

| Challenge                    | Echo's Approach              |
| ---------------------------- | ---------------------------- |
| Missing environmental sounds | Sound detection              |
| Audio-only notifications     | Visual alerts                |
| Difficulty noticing alerts   | Vibration notifications      |
| Different personal needs     | Customizable sound selection |
| No easy way to review alerts | Detection history            |

## Technology Stack

Echo is developed for Android using modern mobile development technologies.

| Technology             | Purpose                                                        |
| ---------------------- | -------------------------------------------------------------- |
| Kotlin                 | Main programming language                                      |
| Android Studio         | Development environment                                        |
| Jetpack Compose        | User interface development                                     |
| Material 3             | UI components and design                                       |
| Sound Recognition / ML | Environmental sound detection                                  |
| MediaPipe / YAMNet     | Machine-learning technologies considered for sound recognition |

The final recognition architecture may evolve as the project develops.

## Branding

**App Name:** Echo

**Official Slogan:** Because Every Sound Matters.

**Brand Colors:**

| Color          | Hex Code  | Usage                   |
| -------------- | --------- | ----------------------- |
| Dark Purple    | `#0B0717` | Primary background      |
| Purple         | `#7C5CFF` | Main accent             |
| Light Lavender | `#E9DDFF` | Light surfaces and text |
| White          | `#FFFFFF` | Primary text and logo   |

The Echo identity combines a white ear-shaped symbol with purple sound waves, representing the connection between hearing, sound awareness, and accessibility.

## Getting Started

### Requirements

- Android Studio
- Android SDK
- A compatible Android device or emulator
- Git

### Installation

1. Clone the repository:

```bash
git clone https://github.com/YOUR-USERNAME/Echo.git
```

2. Open the project in Android Studio.

3. Allow Gradle to synchronize the project.

4. Connect an Android device or start an emulator.

5. Click **Run** to build and launch Echo.

Replace `YOUR-USERNAME` with your GitHub username and adjust the repository URL if necessary.

## How It Works

Echo follows a simple workflow:

```text
Environmental Sound
        |
        v
  Sound Detection
        |
        v
  Sound Recognition
        |
        v
   Visual Alert
        +
  Vibration Alert
        |
        v
   User Awareness
```

Users can select the sounds they want to monitor and receive accessible notifications when those sounds are detected.

## Privacy & Accessibility

Privacy and accessibility are important parts of Echo's design.

- Microphone access is required for sound monitoring.
- Users should be informed when microphone monitoring is active.
- Audio data should be handled securely and transparently.
- On-device processing is preferred where practical.
- The interface aims to support both English and Arabic.
- Accessibility should remain a priority throughout development.

## Limitations

Echo is an assistive awareness tool, not a replacement for hearing aids, emergency alert systems, smoke alarms, or other safety-critical devices.

Sound detection accuracy may vary depending on device hardware, environmental noise, distance, and implementation.

Users should continue to rely on certified safety systems for emergency warnings.

