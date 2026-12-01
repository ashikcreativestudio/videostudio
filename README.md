# Video Studio Pro

GitHub Pages-এ চালানোর জন্য স্ট্যাটিক সাইট (কোনো সার্ভার লাগে না)।

## GitHub-এ চালু করার ধাপ
1. নতুন repository বানান এবং এই ফোল্ডারের সব ফাইল (index.html, css/, js/) আপলোড করুন।
2. Settings → Pages → Branch: `main` / `(root)` → Save।
3. কিছুক্ষণ পর `https://<username>.github.io/<repo>/` লিংকে সাইট চালু হবে।

## নোট
- Chrome বা Edge ডেস্কটপ সবচেয়ে ভালো। রেন্ডারের সময় ট্যাব খোলা রাখুন।
- Gemini API key ও চ্যানেল সেটিংস শুধু আপনার ব্রাউজারের localStorage-এ থাকে।
- হিস্টরি ব্রাউজারের IndexedDB-তে সেভ হয়। ব্রাউজার ডেটা মুছলে হিস্টরিও যাবে।
- Auto voice-over (Whisper) প্রথমবার মডেল ডাউনলোড করে, ইন্টারনেট লাগে।
