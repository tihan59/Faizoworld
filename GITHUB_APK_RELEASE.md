# GitHub-এ কোনো ঝামেলা ছাড়া ১ ক্লিকে FaizoWorld APK পাবলিশ করুন

আপনাকে কোনো কমান্ড চালাতে হবে না বা আলাদা Keystore বানাতে হবে না। সবকিছু অটোমেটিক সেটআপ করা হয়েছে—শুধু নিচের ৩টি সহজ ধাপ ফলো করুন:

---

## ধাপ ১: এই আপডেটেড কোডটি GitHub-এ পাঠান

1. AI Studio-র উপরের সেটিংস / GitHub বাটন থেকে **Push to GitHub** দিন (যাতে `.github/workflows/release-apk.yml` ফাইলটি আপনার GitHub রিপোজিটরিতে চলে যায়)।

---

## ধাপ ২: GitHub-এ গিয়ে ১ বার **Run workflow** চাপুন

1. ব্রাউজারে আপনার **GitHub রিপোজিটরি** খুলুন।
2. উপরের মেনু থেকে **Actions** ট্যাবে ক্লিক করুন।
3. বাম পাশ থেকে **Build & Publish APK** সিলেক্ট করুন।
4. ডান পাশে **Run workflow** বাটনে ক্লিক করে ভার্সন নম্বর দিন (যেমন `1.0.0`) এবং সবুজ **Run workflow** বাটন চাপুন।

*(বিঃদ্রঃ আপনি চাইলে `main` ব্রাঞ্চে কোড পুশ করলেও অটোমেটিক APK তৈরি হয়ে Actions-এর নিচে **Artifacts** অংশে জমা হবে।)*

---

## ধাপ ৩: GitHub Releases থেকে APK ডাউনলোড করুন

1. বিল্ড শেষ হতে প্রায় ২–৪ মিনিট লাগবে (সবুজ টিক চিহ্ন এলে কাজ শেষ)।
2. এবার আপনার GitHub রিপোজিটরির মূল পেজের ডান দিকে থাকা **Releases** অংশে যান।
3. সেখানে `FaizoWorld v1.0.0` দেখতে পাবেন—তার ভেতরে থাকা **`FaizoWorld-1.0.0.apk`** ফাইলটিতে ক্লিক করলেই সরাসরি আপনার ফোন বা পিসিতে ডাউনলোড হয়ে যাবে।

---

## কেন আগে ফেইল হয়েছিল এবং এখন কীভাবে ফিক্স হয়েছে?

- আগে রিপোজিটরিতে `./gradlew` না থাকায়, `debug.keystore` না থাকায় এবং `google-services.json` না থাকলে `default_web_client_id` এরর আসত—এখন সবগুলোই অটোমেটিক ফিক্স করা হয়েছে।
- এখন ওয়ার্কফ্লো নিজে থেকেই **Gradle 9.3.1** সেটআপ করে নেয় এবং Keystore না থাকলে অটোমেটিক `debug.keystore` তৈরি করে APK বিল্ড করে।
- *(নোট: AI Studio থেকে পুশ করার সময় যদি `app/google-services.json` ফাইলটি GitHub-এ না যায়, তবে APK ইনস্টল হবে কিন্তু Firebase লগইন চালু রাখতে GitHub-এর `app/` ফোল্ডারে `google-services.json` ফাইলটি আপলোড করে দিন।)*

---

## (ঐচ্ছিক) ভবিষ্যতে Play Store Release Keystore যোগ করতে চাইলে

আপনি যদি কখনো আলাদা Play Store Release APK বানাতে চান, শুধু GitHub রিপোজিটরির **Settings → Secrets and variables → Actions**-এ `ANDROID_KEYSTORE_BASE64`, `ANDROID_STORE_PASSWORD`, এবং `ANDROID_KEY_PASSWORD` যোগ করে আবার **Run workflow** চাপলেই অটোমেটিক R8-মিনিফায়েড Release APK তৈরি হয়ে যাবে।
