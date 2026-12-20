# APK banane ka tareeka (bina coding ke)

## Bhaag 1: GitHub account
1. Browser me https://github.com kholein, **Sign up** dabayein, email se free account banayein.
2. Email verify karein.

## Bhaag 2: Naya repository (project ka dibba)
1. Login ke baad ooper right me **+** dabayein, phir **New repository**.
2. Repository name: `sanstha-receipt`
3. **Private** chunein (taki aapka code aur QR/logo sirf aapko dikhe).
4. **Create repository** dabayein.

## Bhaag 3: Files upload karna
1. Is zip (`SansthaReceipt.zip`) ko phone/laptop me **Extract** karein.
2. Repository ke page par **uploading an existing file** link dabayein
   (ya **Add file > Upload files**).
3. Extract hue folder ke **andar ki saari files aur folders** (app, .github, build.gradle.kts, settings.gradle.kts, gradle.properties) drag-drop karein.
   - Dhyan: `SansthaReceipt` folder ke ANDAR ka saaman upload karein, folder ko khud nahi.
   - Phone par ho to browser me "Desktop site" ON karein.
4. Neeche **Commit changes** dabayein.

### Agar `.github` folder upload nahi hua
(Kai baar chhupe hue folder drag-drop me nahi jaate)
1. **Add file > Create new file** dabayein.
2. Naam ke box me likhein: `.github/workflows/build.yml`  (slash likhte hi folder ban jayega)
3. Zip ke andar wali `build.yml` file ka poora text copy karke yahan paste karein.
4. **Commit changes** dabayein.

## Bhaag 4: APK banwana
1. Repository me ooper **Actions** tab dabayein.
2. Agar "I understand my workflows, enable them" dikhe to use dabayein.
3. Left me **Build APK** chunein, right me **Run workflow** > **Run workflow**.
   (Upload karte hi ye apne aap bhi shuru ho jata hai.)
4. 4-8 minute rukein. Hari tick (✔) aaye to taiyar.
5. Us run par click karein, neeche **Artifacts** me **Sanstha-Receipt-APK** dabayein, zip download hoga.
6. Zip extract karein to `app-debug.apk` milegi.

**Agar laal ✘ aaye:** us run par click karke error wali line ka screenshot ya text mujhe bhejein, main theek kar dunga.

## Bhaag 5: Phone me install
1. `app-debug.apk` phone me bhejein (WhatsApp/Drive/USB).
2. Phone me file kholein. "Unknown sources / Is source se install ki anumati" aaye to **Allow** karein.
3. App kholte hi **SMS aur Notification ki permission Allow** karein. Zaroori hai.
4. "पुराने SMS लाएँ" dabayein, 9476 wale purane SMS bhi aa jayenge.

## Baad me logo / QR / dastakhat badalna ho
GitHub me `app/src/main/assets/` folder kholein, **Add file > Upload files** se
`logo.png`, `qr.png`, `sign.png` (isi naam se) dobara daalein, **Commit** karein, naya APK apne aap banega.
(Abhi in teeno ko aapke letter ki image se kaat kar rakha hai. Behtar quality ki original file ho to yahi badal dein.)
