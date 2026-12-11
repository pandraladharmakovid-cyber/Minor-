<p align="center">
  <a href="downloads/MINOR-v4.0.0.apk">
    <img src="assets/minor-readme-banner.gif" alt="Animated MINOR banner — a safer digital childhood, version 4.0.0" width="100%">
  </a>
</p>

<p align="center">
  <a href="downloads/MINOR-v4.0.0.apk"><img src="https://img.shields.io/badge/Download-v4.0.0-9b7cff?style=for-the-badge&logo=android&logoColor=white" alt="Download MINOR version 4.0.0"></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-3ddc84?style=for-the-badge&logo=android&logoColor=white" alt="Android 8.0 and newer">
  <a href="https://minor-app-ashy.vercel.app/"><img src="https://img.shields.io/badge/Website-Vercel-ffffff?style=for-the-badge&logo=vercel&logoColor=black" alt="MINOR website on Vercel"></a>
</p>

<h1 align="center">MINOR — a safer digital childhood</h1>

<p align="center"><strong>Protect without restricting. Guide without controlling. Secure without compromising freedom.</strong></p>

MINOR is an Android child-safety app presented through a responsive, interactive product site. The site pairs a cinematic feature tour with real app-screen previews and a direct download for the **MINOR v4.0.0 APK**.

## Live deployment

The production site is [minor-app on Vercel](https://minor-app-ashy.vercel.app/). The connected Vercel team currently requires SSO for deployments without a custom domain, so visitors outside the team may be asked to sign in. The APK is also available directly from this public GitHub repository.

## Scan to visit the website

Scan this QR code to open the MINOR website. The downloadable PNG and print-ready SVG are in `assets/`.

<p align="center">
  <a href="https://minor-app-ashy.vercel.app/"><img src="assets/minor-website-qr.png" alt="QR code that opens the MINOR website" width="300"></a>
</p>

## Download MINOR 4.0.0

**[⬇ Download the Android APK](downloads/MINOR-v4.0.0.apk)** · [Direct GitHub download](https://raw.githubusercontent.com/pandraladharmakovid-cyber/Minor-/arena/f9e114b2-minor/downloads/MINOR-v4.0.0.apk) · 52.7 MB · Android 8.0+

The download button in the animated banner above links directly to the APK. After downloading, open the file and follow Android's on-screen installation prompts. Android may ask you to allow installs from the app you used to download it.

<details>
  <summary>Verify the APK checksum</summary>

  ```text
  SHA-256  97599ab720b7550b0f99b57b715d1486c29685647ecaae70b391c9640e23ec18
  ```

  Linux: `sha256sum downloads/MINOR-v4.0.0.apk`  ·  macOS: `shasum -a 256 downloads/MINOR-v4.0.0.apk`
</details>

## What MINOR covers

| Protection | In the app tour |
| --- | --- |
| **Guardian dashboard** | Master Shield and at-a-glance protection status |
| **Child launcher** | Choose which apps are available to your child |
| **Web filter** | Start web protection and check a domain |
| **In-app protection** | Screen-content protection in supported apps |
| **Eye Care** | Viewing-distance reminders |
| **Ear Care** | Volume limits and listening-break reminders |
| **Screen time** | Daily allowances and per-app limits |
| **Guardian security** | PIN-protected controls and security status |

The product site describes on-device screen checks and explains that Eye Care does not save camera frames. Review Android's permission prompts and the app's in-product settings as you configure it.

## Explore the website

- **Feature tour:** scroll through eight guided scenes, with animated screen focus and controls.
- **Tour video:** open the built-in player for the narrated walkthrough.
- **Responsive design:** optimized for desktop and mobile screens.
- **Release section:** download the same version 4.0.0 APK included in this repository.

## Run locally

This is a static HTML, CSS, and JavaScript site; no package install or build step is needed.

```bash
python -m http.server 8000
```

Then open <http://localhost:8000>.

## Repository layout

```text
.
├── assets/minor-readme-banner.gif   # looping animated README artwork
├── assets/minor-website-qr.png     # scan-to-open website QR
├── assets/minor-website-qr.svg     # scalable print version of the QR
├── downloads/MINOR-v4.0.0.apk      # Android release, v4.0.0
├── screens/                        # app-screen imagery
├── index.html                      # product landing page
├── style.css                       # responsive styling and motion
├── tour.js                         # interactive feature tour
├── minor-tour.mp4                  # narrated walkthrough
├── build.sh                        # assemble static Vercel output
└── vercel.json                     # APK download headers
```

## Release integrity

- **File:** `downloads/MINOR-v4.0.0.apk`
- **Size:** 52,696,973 bytes
- **SHA-256:** `97599ab720b7550b0f99b57b715d1486c29685647ecaae70b391c9640e23ec18`
