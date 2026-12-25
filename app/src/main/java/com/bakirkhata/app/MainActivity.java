package com.bakirkhata.app;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.text.InputType;

import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.util.HashMap;
import java.util.Map;

public class MainActivity extends Activity {
    private FirebaseAuth auth;
    private FirebaseFirestore db;
    private LinearLayout page;
    private EditText email, password, storeName;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        try {
            FirebaseApp.initializeApp(this);
            auth = FirebaseAuth.getInstance();
            db = FirebaseFirestore.getInstance();
            showAuth();
        } catch (Exception e) {
            showMessage("Firebase চালু করা যায়নি। কনফিগারেশন পরীক্ষা প্রয়োজন।");
        }
    }

    private int dp(float n) { return (int)(n * getResources().getDisplayMetrics().density); }

    private TextView text(String value, int size, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value); t.setTextSize(size);
        t.setTextColor(0xFF202124);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setPadding(0, dp(8), 0, dp(8));
        return t;
    }

    private void base(String title, String subtitle) {
        ScrollView scroll = new ScrollView(this);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(22), dp(30), dp(22), dp(24));
        page.setBackgroundColor(0xFFF7F8FA);
        scroll.addView(page);
        setContentView(scroll);
        TextView heading = text(title, 27, true);
        heading.setTextColor(0xFF176B45);
        page.addView(heading);
        page.addView(text(subtitle, 14, false));
    }

    private EditText field(String hint, int type) {
        EditText e = new EditText(this);
        e.setSingleLine(true); e.setHint(hint); e.setTextSize(16);
        e.setInputType(type);
        e.setPadding(dp(14), dp(10), dp(14), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(8), 0, dp(8));
        page.addView(e, lp);
        return e;
    }

    private Button button(String label, Runnable action) {
        Button b = new Button(this);
        b.setText(label); b.setAllCaps(false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(7), 0, dp(7));
        page.addView(b, lp);
        b.setOnClickListener(v -> action.run());
        return b;
    }

    private void showAuth() {
        base("বাকির খাতা", "দোকানের হিসাব রাখুন সহজে");
        page.addView(text("মালিকের ইমেইল ও পাসওয়ার্ড দিয়ে প্রবেশ করুন। প্রথমবার হলে নতুন মালিক অ্যাকাউন্ট তৈরি করুন।", 15, false));
        email = field("ইমেইল ঠিকানা", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        password = field("পাসওয়ার্ড (কমপক্ষে ৬ অক্ষর)", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        button("লগইন", this::login);
        button("নতুন মালিক অ্যাকাউন্ট তৈরি", this::registerOwner);
        page.addView(text("নোট: এই প্রাথমিক সংস্করণে ইমেইল/পাসওয়ার্ড লগইন সংযুক্ত করা হয়েছে। দোকানের হিসাবের মডিউলগুলো পরবর্তী ধাপে যোগ হবে।", 12, false));
    }

    private boolean valid() {
        if (email.getText().toString().trim().isEmpty() || password.getText().toString().length() < 6) {
            Toast.makeText(this, "সঠিক ইমেইল ও কমপক্ষে ৬ অক্ষরের পাসওয়ার্ড দিন", Toast.LENGTH_LONG).show();
            return false;
        }
        return true;
    }

    private void login() {
        if (!valid()) return;
        auth.signInWithEmailAndPassword(email.getText().toString().trim(), password.getText().toString())
            .addOnSuccessListener(r -> showHome())
            .addOnFailureListener(e -> Toast.makeText(this, "লগইন হয়নি: " + e.getLocalizedMessage(), Toast.LENGTH_LONG).show());
    }

    private void registerOwner() {
        if (!valid()) return;
        auth.createUserWithEmailAndPassword(email.getText().toString().trim(), password.getText().toString())
            .addOnSuccessListener(r -> {
                Map<String,Object> profile = new HashMap<>();
                profile.put("email", email.getText().toString().trim());
                profile.put("role", "owner");
                profile.put("createdAt", System.currentTimeMillis());
                db.collection("users").document(auth.getCurrentUser().getUid()).set(profile, SetOptions.merge())
                    .addOnSuccessListener(v -> showHome())
                    .addOnFailureListener(e -> Toast.makeText(this, "প্রোফাইল সংরক্ষণ হয়নি: " + e.getLocalizedMessage(), Toast.LENGTH_LONG).show());
            })
            .addOnFailureListener(e -> Toast.makeText(this, "অ্যাকাউন্ট তৈরি হয়নি: " + e.getLocalizedMessage(), Toast.LENGTH_LONG).show());
    }

    private void showHome() {
        base("বাকির খাতা", "Firebase-এ মালিক হিসেবে প্রবেশ সফল হয়েছে");
        page.addView(text("পরবর্তী ধাপ: কাস্টমার, সাপ্লায়ার, পণ্য, বিক্রি, ক্রয়, স্টক ও ক্যাশবক্স মডিউল যোগ করা।", 16, false));
        page.addView(text("এই সংস্করণটি এখনো পূর্ণাঙ্গ দোকান-হিসাব অ্যাপ নয়। বাস্তব হিসাব এখানে সংরক্ষণ করবেন না।", 14, true));
        button("লগআউট", () -> { auth.signOut(); showAuth(); });
    }

    private void showMessage(String message) {
        base("বাকির খাতা", message);
    }
}
