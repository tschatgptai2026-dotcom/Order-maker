# Order Maker — Tokyo Sat L.L.C. & Mohammed Mahabub Perfumes L.L.C.

100% **offline Android application** (no internet permission required) for salesmen to create customer orders, auto-calculate **5% VAT** (VAT-exclusive pricing), track **FOC** quantities, manage separate item catalogs, export daily CSV sheets, back up data, and share branded bilingual **A4 PDF** orders.

## Features Included

- **Two Companies (Separate Item Lists & Order Numbers)**
  - **Tokyo Sat L.L.C.** (TRN `100260566300003`, Prefix `TS-`)
  - **Mohammed Mahabub Perfumes L.L.C.** (TRN `100256614700003`, Prefix `MP-`)
- **Invoice Type Selection:** `CREDIT` | `CASH` | `ADVANCE`
- **Car No. Box:** Saved once in **Settings**, printed on every order PDF
- **Customer Code & Name:** Direct entry with automatic autocomplete from previous orders
- **Item Columns:** Item Code, Item Name, Unit (default `PCS`), Sale Qty (decimals supported), FOC Qty (decimals supported), Price Excl. VAT (decimals supported), VAT 5%, Line Total
- **Exact Decimal Math:** `BigDecimal` calculations with AED Amount in Words on PDF
- **Item List Management:** Add/Edit/Delete items, bulk import from **CSV or Excel (`.xlsx`)**, export template & catalog
- **Branded Bilingual A4 PDF:** English & Arabic header with real company logos, TRN, multi-page support, in-app preview, and instant sharing (WhatsApp / Email / Print)
- **Order History:** Filter by `ALL`/`CREDIT`/`CASH`/`ADVANCE`, search, view PDF, edit, duplicate, delete
- **End-of-Day CSV Export:** Today / Last 7 Days / Last 30 Days / All Orders (single company or both) for Excel / Tally / ERP
- **One-Tap Backup & Restore:** Full `.zip` backup of items, orders, and company settings
- **Optional Manager PIN Lock:** Protect Item List, Settings, and optionally lock price edits during orders

---

## How to Build & Download the `.apk` (via GitHub Actions)

You do **not** need Android Studio on your PC.

1. Create a new **private repository** on [GitHub](https://github.com/new) (e.g., `order-maker-android`).
2. Upload/push all files from this folder into the repository — make sure the hidden `.github/workflows/build-apk.yml` folder is included!
   - **Recommended easiest method:** Install **GitHub Desktop**, click *Add Existing Repository* (or create repo here), commit all files, and click *Publish repository*.
   - *(Note: The GitHub web uploader sometimes skips hidden folders like `.github`, so GitHub Desktop or `git` CLI is best!)*
3. Open your repository on GitHub and click the **Actions** tab.
4. Click the running **Build Android APK** workflow (it starts automatically on push to `main`). Wait ~3–4 minutes until it shows a green check mark.
5. Scroll to **Artifacts** at the bottom of the workflow summary and download **OrderMaker-APK**.
6. Unzip the download to get **`OrderMaker-Tokyosat-Mahabub.apk`**, transfer it to the salesman's Android phone (USB / WhatsApp / Drive), tap it to install (allow *"Install from unknown sources"* if prompted).

---

## How Admin Releases a Price or New Item Update

Salesmen **cannot** change prices, add items, or delete items inside the app. Only **Admin** updates the master catalog and releases an app update:

1. Replace/edit `app/src/main/assets/tokyosat_items.csv` and/or `app/src/main/assets/mahabub_items.csv` with your updated items and prices.
2. In `app/build.gradle.kts`, bump `versionCode` (+1) and `versionName` (e.g., `1.2.0`).
3. In `app/src/main/java/com/tokyosat/ordermaker/data/AppDatabase.kt`, bump `CATALOG_VERSION` (+1).
4. Commit & Push in **GitHub Desktop** — GitHub Actions builds your new `.apk` automatically.
5. Upload the new `.apk` to **Google Drive** (set sharing to *"Anyone with the link"*), and optionally update your `update.json` file on Google Drive:
   ```json
   {
     "versionCode": 3,
     "versionName": "1.2.0",
     "apkUrl": "https://drive.google.com/file/d/YOUR_APK_FILE_ID/view",
     "notes": "Updated prices and added new items."
   }
   ```
6. Paste your Google Drive `update.json` link (or direct APK link) once in **Settings → App Update Link**. Salesmen simply tap **Check for App Update** on the Dashboard to download & install the new APK — all saved orders are preserved and the new price list loads automatically!
