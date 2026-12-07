# jremotedesktop

A simple zero dependency HTTP based Java remote desktop server.

Features
 - The basics (keyboard, mouse, video)
 - Bidirectional Clipboard sharing
 - Easy to set up
 - Windows and Linux support

> This program may not work on Wayland desktop sessions on linux, and MacOS is untested.

![App Screenshot](images/2026-12-06_15-38.png)

Java 21 Runtime is required to run this application.
## How to run
```
java -jar jremotedesktop-0.0.1.jar
```

## To rerun the setup wizard
```
java -jar jremotedesktop-0.0.1.jar setup
```

---

## Building from source
```
git clone https://github.com/I-love-marsh-mellos/jremotedesktop.git
cd jreremotedesktop
./gradlew clean jar
```

---

* Icons provided by [Google Material Symbols / Material Icons](https://google.com), licensed under the [Apache License 2.0](https://apache.org).
