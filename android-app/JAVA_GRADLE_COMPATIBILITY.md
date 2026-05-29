
# Java & Gradle Compatibility Guide

This document explains the Java and Gradle version requirements for this Android project.

## Current Configuration

- **Java Version**: 21
- **Gradle Version**: 9.1
- **Android Gradle Plugin**: 8.7.3
- **Kotlin**: 1.9.22 (JVM Target: 21)

## Why Java 21?

Java 21 is a Long-Term Support (LTS) release that provides:
- Modern language features
- Performance improvements
- Better security
- Long-term support and updates

## Why Gradle 9.1?

Gradle 9.1 is required because:
- Gradle 8.2 only supports Java 8-19
- Gradle 9.x supports Java 8-21
- This allows us to use Java 21 features

## Version Compatibility Matrix

| Gradle Version | Supported Java Versions | Android Gradle Plugin |
|----------------|------------------------|----------------------|
| 8.2            | 8-19                   | 8.2.x                |
| 9.0            | 8-21                   | 8.6+                 |
| 9.1            | 8-21                   | 8.7+                 |

## Installation Guide

### Option 1: Automatic (Recommended)

The Gradle wrapper will automatically download the correct Gradle version:

```bash
cd android-app
./gradlew --version  # Downloads Gradle 9.1 if needed
```

### Option 2: Install Gradle Manually

If you prefer to install Gradle globally:

**macOS (Homebrew):**
```bash
brew install gradle
```

**Linux (SDKMAN):**
```bash
sdk install gradle 9.1
```

**Windows (Chocolatey):**
```bash
choco install gradle --version=9.1
```

## Checking Your Setup

### Verify Java Version

```bash
java -version
# Should show: openjdk version "21.x.x"
```

### Verify Gradle Version

```bash
cd android-app
./gradlew --version
# Should show: Gradle 9.1
```

### Verify JDK in Android Studio

1. Open **File** → **Project Structure**
2. Check **SDK Location** → **JDK location**
3. Ensure it points to JDK 21

## Troubleshooting

### "Incompatible Gradle JVM version" Error

**Problem**: Gradle 8.2 doesn't support Java 21

**Solution**: The gradle-wrapper.properties has been updated to use Gradle 9.1. Run:
```bash
./gradlew --version  # Force wrapper to download correct version
```

### "Could not find Java 21"

**Problem**: JDK 21 not installed or not in PATH

**Solution**: Install JDK 21:
- Oracle JDK: https://www.oracle.com/java/technologies/downloads/#java21
- OpenJDK (Adoptium): https://adoptium.net/temurin/releases/?version=21

### Android Studio Can't Find JDK 21

**Problem**: Android Studio using older JDK

**Solution**:
1. Download JDK 21
2. In Android Studio: **File** → **Settings** (or **Preferences** on Mac)
3. Navigate to **Build, Execution, Deployment** → **Build Tools** → **Gradle**
4. Set **Gradle JDK** to JDK 21

### Gradle Sync Failed

**Problem**: Gradle can't sync with Java 21

**Solution**:
```bash
# Clear Gradle cache
rm -rf ~/.gradle/caches/
rm -rf ~/.gradle/wrapper/

# Re-sync
cd android-app
./gradlew clean build
```

## Build Configuration Files

### gradle-wrapper.properties
```properties
distributionUrl=https\://services.gradle.org/distributions/gradle-9.1-bin.zip
```

### build.gradle (project level)
```gradle
classpath 'com.android.tools.build:gradle:8.7.3'
```

### app/build.gradle
```gradle
compileOptions {
    sourceCompatibility JavaVersion.VERSION_21
    targetCompatibility JavaVersion.VERSION_21
}

kotlinOptions {
    jvmTarget = '21'
}
```

## Downgrading (Not Recommended)

If you absolutely need to use Java 17 instead:

1. Change `gradle-wrapper.properties`:
   ```properties
   distributionUrl=https\://services.gradle.org/distributions/gradle-8.5-bin.zip
   ```

2. Change `app/build.gradle`:
   ```gradle
   compileOptions {
       sourceCompatibility JavaVersion.VERSION_17
       targetCompatibility JavaVersion.VERSION_17
   }
   
   kotlinOptions {
       jvmTarget = '17'
   }
   ```

3. Update project `build.gradle`:
   ```gradle
   classpath 'com.android.tools.build:gradle:8.5.0'
   ```

However, we **strongly recommend** staying with Java 21 for the best experience.

## Resources

- [Gradle Compatibility Matrix](https://docs.gradle.org/current/userguide/compatibility.html)
- [Android Gradle Plugin Release Notes](https://developer.android.com/build/releases/gradle-plugin)
- [Java SE 21 Documentation](https://docs.oracle.com/en/java/javase/21/)
- [Adoptium JDK Downloads](https://adoptium.net/)

## Support

If you continue to have issues:
1. Ensure JDK 21 is properly installed
2. Check Android Studio's Gradle JDK setting
3. Clear Gradle caches
4. Invalidate caches in Android Studio: **File** → **Invalidate Caches / Restart**
