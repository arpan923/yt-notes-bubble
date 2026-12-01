# YT Notes Bubble

A floating bubble for Android. While watching a YouTube lecture, tap the bubble to fetch the
video's full transcript, then send it to the Claude app, which turns it into lecture notes.
You can share Claude's notes back into the bubble app to keep them.

It uses no API key and has no extra cost: the transcript goes to your normal Claude app.

---

## Get the APK, option A: GitHub (free, no software to install)

1. Sign in at https://github.com and click **New repository**. Give it a name like
   `yt-notes-bubble` (Private is fine), then click **Create repository**.
2. Click **uploading an existing file**, unzip this project on your computer, and drag **all the
   files and folders inside `YTNotesBubble`** into the page. Then click **Commit changes**.
3. Check that the file `.github/workflows/build-apk.yml` is in the repo. Some computers hide
   folders whose names start with a dot, so it may get skipped. If it's missing:
   **Add file → Create new file**, type the name `.github/workflows/build-apk.yml`, paste in
   the contents of that file, and click **Commit**.
4. Open the **Actions** tab. The "Build APK" job starts on its own; if it doesn't, click
   **Run workflow**. It takes about 3–5 minutes.
5. Open the finished run (green tick), scroll to **Artifacts**, and download
   **YT-Notes-Bubble-APK**. Unzip it to get `YT-Notes-Bubble.apk`.

## Get the APK, option B: Android Studio

Open the `YTNotesBubble` folder in Android Studio, then choose **Build → Build APK(s)**.
The APK is saved to `app/build/outputs/apk/debug/`.

---

## Install and set up on the phone

1. Copy the APK to your phone and open it. Allow "Install unknown apps" when Android asks.
2. Open **YT Notes Bubble** and tap **Allow display over other apps**, then switch it on.
3. Allow notifications and tap **Start bubble**.

## Use

1. In YouTube, open a video, then tap **Share → Copy link**.
2. Tap the bubble, then **Yes, fetch**.
3. Tap **Send to Claude**. In Claude, tap **Send**.
4. To keep the notes: long-press Claude's reply, tap **Share**, and pick **YT Notes Bubble**.

Shortcut: in YouTube, **Share → YT Notes Bubble** also works.
To move the bubble, drag it. To close it, long-press it or tap **Stop** in the notification.

## Settings (in the app)

- **Instructions for Claude:** edit the note format however you like.
- **Caption languages:** default `en, hi, bn`. Manual captions are preferred over auto-generated ones.
- **Timestamps:** on or off.

## Notes

- Videos without captions can't be transcribed.
- Very long transcripts (several hours) are sent to Claude as a `.txt` attachment.
- If YouTube changes how captions work and fetching stops, the fix goes in
  `TranscriptFetcher.java`.
