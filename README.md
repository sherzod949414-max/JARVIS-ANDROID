# OMNIA

**OMNIA — Personal AI Platform for Android**

An extensible Android AI assistant with a modular agent backend.

## Project identity
- Product name: OMNIA
- Android application label: OMNIA
- Gradle project name: OMNIA
- Backend service: OMNIA Unlimited Agent Core

## Components
- Android app: `app/`
- AI backend: `omnia-core/`
- Extensible capability catalog: `omnia-core/modules.py`
- Backend setup: `OMNIA-CORE-README.md`

## Build Android APK
Run the GitHub Actions workflow **Build OMNIA APK** or build locally with:
```bash
gradle assembleDebug
```

## Backend
See [OMNIA Core setup](OMNIA-CORE-README.md). Configure provider credentials as private server environment variables; never place API keys in the Android app or commit them.

## Important
The modular catalog is an extensibility framework, not a claim that every listed integration is already implemented. External actions require their own connectors, permissions, testing and user approval. The backend currently connects to a configured model provider; it is not a separately trained foundation model.
