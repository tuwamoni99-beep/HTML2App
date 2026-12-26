package com.bakirkhata.app;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import android.os.Bundle;
import android.graphics.Typeface;
import android.text.InputType;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import android.widget.Toast;

import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning;

import java.util.Locale;
import java.util.UUID;

public class MainActivity extends Activity {
    private static final int REQUEST_EXPORT_CSV = 4107;
    private FirebaseAuth auth;
    private FirebaseFirestore cloud;
    private LedgerDatabase ledger;
    private LinearLayout page;
    private EditText email, password;
    private String storeId;
    private boolean isOwner;
    private java.util.Map<String, Boolean> staffPermissions = new java.util.HashMap<>();
    private boolean cloudSyncInProgress = false;
    private boolean suppressNextHomeSync = false;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        try {
            FirebaseApp.initializeApp(this);
            auth = FirebaseAuth.getInstance();
            cloud = FirebaseFirestore.getInstance();
            ledger = new LedgerDatabase(this);
            if (auth.getCurrentUser() != null) routeSignedInUser();
            else showAuth();
        } catch (Exception e) {
            showMessage("অ্যাপ চালু করা যায়নি: " + e.getLocalizedMessage());
        }
    }

    private int dp(float n) { return (int)(n * getResources().getDisplayMetrics().density); }

    private TextView text(String value, int size, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value); t.setTextSize(size); t.setTextColor(0xFF202124);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setPadding(0, dp(8), 0, dp(8));
        return t;
    }

    private void base(String title, String subtitle) {
        ScrollView scroll = new ScrollView(this);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20), dp(24), dp(20), dp(24));
        page.setBackgroundColor(0xFFF7F8FA);
        scroll.addView(page);
        setContentView(scroll);
        TextView heading = text(title, 26, true);
        heading.setTextColor(0xFF176B45);
        page.addView(heading);
        page.addView(text(subtitle, 14, false));
    }

    private EditText field(String hint, int type) {
        EditText e = new EditText(this);
        e.setSingleLine(true); e.setHint(hint); e.setTextSize(16); e.setInputType(type);
        e.setPadding(dp(12), dp(8), dp(12), dp(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(5), 0, dp(5)); page.addView(e, lp);
        return e;
    }

    private Button button(String label, Runnable action) {
        Button b = new Button(this); b.setText(label); b.setAllCaps(false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(5), 0, dp(5)); page.addView(b, lp);
        b.setOnClickListener(v -> action.run()); return b;
    }

    private void showAuth() {
        base("Shop Management\nদোকান ব্যবস্থাপনা", "দোকানের হিসাব রাখুন সহজে");
        page.addView(text("মালিকের ইমেইল ও পাসওয়ার্ড দিয়ে প্রবেশ করুন। প্রথমবার হলে নতুন মালিক অ্যাকাউন্ট তৈরি করুন।", 15, false));
        email = field("ইমেইল ঠিকানা", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        password = field("পাসওয়ার্ড (কমপক্ষে ৬ অক্ষর)", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        button("লগইন", this::login);
        button("নতুন মালিক অ্যাকাউন্ট তৈরি", this::registerOwner);
        button("কর্মচারী হিসেবে যোগ দিন", this::showStaffRequestForm);
        page.addView(text("এটি প্রাথমিক নির্মাণ সংস্করণ। পূর্ণ হিসাবের আগে নিরাপত্তা ও সিঙ্ক পরীক্ষা বাকি।", 12, false));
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
            .addOnSuccessListener(r -> routeSignedInUser())
            .addOnFailureListener(e -> toast("লগইন হয়নি: " + e.getLocalizedMessage()));
    }

    private void registerOwner() {
        if (!valid()) return;
        auth.createUserWithEmailAndPassword(email.getText().toString().trim(), password.getText().toString())
            .addOnSuccessListener(r -> {
                storeId = auth.getCurrentUser().getUid();
                cloud.collection("users").document(storeId).set(new java.util.HashMap<String,Object>() {{
                    put("email", auth.getCurrentUser().getEmail()); put("role", "owner");
                    put("storeId", storeId); put("active", true);
                    put("createdAt", System.currentTimeMillis());
                }}).addOnSuccessListener(v -> { isOwner = true; showHome(); })
                  .addOnFailureListener(e -> { toast("মালিকের ক্লাউড প্রোফাইল তৈরি হয়নি। নিরাপত্তার কারণে কর্মচারী যোগ করার সুবিধা চালু হবে না।"); showAuth(); });
            })
            .addOnFailureListener(e -> toast("অ্যাকাউন্ট তৈরি হয়নি: " + e.getLocalizedMessage()));
    }


    private void routeSignedInUser() {
        if (auth.getCurrentUser() == null) { showAuth(); return; }
        final String uid = auth.getCurrentUser().getUid();
        cloud.collection("users").document(uid).get()
            .addOnSuccessListener(doc -> {
                if (!doc.exists()) { showStaffPendingOrUnregistered(uid); return; }
                String role = doc.getString("role");
                Boolean active = doc.getBoolean("active");
                if ("owner".equals(role)) {
                    storeId = uid; isOwner = true; showHome();
                } else if ("staff".equals(role) && Boolean.TRUE.equals(active)) {
                    storeId = doc.getString("storeId"); isOwner = false;
                    staffPermissions.clear();
                    java.util.Map<String,Object> savedPermissions = (java.util.Map<String,Object>) doc.get("permissions");
                    if (savedPermissions != null) for (String key : savedPermissions.keySet())
                        staffPermissions.put(key, Boolean.TRUE.equals(savedPermissions.get(key)));
                    if (storeId == null || storeId.trim().isEmpty()) { auth.signOut(); showAuth(); toast("দোকানের তথ্য সঠিক নয়"); }
                    else showHome();
                } else if ("staff".equals(role) && Boolean.FALSE.equals(active)) {
                    showStaffDisabled();
                } else {
                    showStaffPendingOrUnregistered(uid);
                }
            })
            .addOnFailureListener(e -> {
                base("Firebase যাচাইয়ে সমস্যা", "অ্যাকাউন্ট তৈরি হয়েছে, কিন্তু ক্লাউড থেকে প্রোফাইল পড়া যাচ্ছে না।");
                String errorCode = e.getClass().getSimpleName();
                String errorMessage = e.getLocalizedMessage();
                page.addView(text("সমস্যার ধরন: " + errorCode, 15, true));
                page.addView(text(errorMessage == null ? "কারণ পাওয়া যায়নি" : errorMessage, 13, false));
                page.addView(text("ইন্টারনেট সংযোগ, Firebase Firestore Rules এবং Firebase প্রকল্পের সেটিংস পরীক্ষা করতে হবে।", 14, false));
                button("আবার চেষ্টা করুন", this::routeSignedInUser);
                button("লগআউট", () -> { auth.signOut(); showAuth(); });
            });
    }

    private void showStaffRequestForm() {
        base("কর্মচারী হিসেবে যোগ দিন", "মালিকের দেওয়া দোকান কোড লিখে কর্মচারী অ্যাকাউন্ট তৈরি করুন।");
        EditText staffEmail = field("আপনার ইমেইল", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        EditText staffPassword = field("পাসওয়ার্ড (কমপক্ষে ৬ অক্ষর)", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        EditText code = field("মালিকের দোকান কোড", InputType.TYPE_CLASS_TEXT);
        button("অনুমতির অনুরোধ পাঠান", () -> {
            String mail = staffEmail.getText().toString().trim();
            String pass = staffPassword.getText().toString();
            String ownerCode = code.getText().toString().trim();
            if (mail.isEmpty() || pass.length() < 6 || ownerCode.isEmpty()) {
                toast("ইমেইল, ৬ অক্ষরের পাসওয়ার্ড ও দোকান কোড দিন"); return;
            }
            auth.createUserWithEmailAndPassword(mail, pass)
                .addOnSuccessListener(result -> {
                    String uid = auth.getCurrentUser().getUid();
                    java.util.Map<String,Object> request = new java.util.HashMap<>();
                    request.put("uid", uid); request.put("email", auth.getCurrentUser().getEmail());
                    request.put("storeId", ownerCode); request.put("status", "pending");
                    request.put("createdAt", System.currentTimeMillis());
                    cloud.collection("staffRequests").document(uid).set(request)
                        .addOnSuccessListener(v -> showStaffPending())
                        .addOnFailureListener(e -> { toast("অনুরোধ পাঠানো যায়নি: " + e.getLocalizedMessage()); showStaffPendingOrUnregistered(uid); });
                })
                .addOnFailureListener(e -> toast("কর্মচারী অ্যাকাউন্ট তৈরি হয়নি: " + e.getLocalizedMessage()));
        });
        button("ফিরে যান", this::showAuth);
    }

    private void showStaffPendingOrUnregistered(String uid) {
        cloud.collection("staffRequests").document(uid).get()
            .addOnSuccessListener(doc -> {
                if (doc.exists()) showStaffPending();
                else {
                    base("অ্যাকাউন্ট অনুমোদিত নয়", "এই ইমেইল কোনো দোকানের কর্মচারী হিসেবে অনুমোদিত হয়নি।");
                    page.addView(text("মালিকের দোকান কোড দিয়ে কর্মচারী হিসেবে যোগদানের অনুরোধ পাঠান।", 14, false));
                    button("অনুরোধ পাঠান", this::showStaffRequestForm);
                    button("লগআউট", () -> { auth.signOut(); showAuth(); });
                }
            })
            .addOnFailureListener(e -> showStaffPending());
    }

    private void showStaffPending() {
        base("অনুমতির অপেক্ষায়", "মালিক আপনার অনুরোধ অনুমোদন করলে এই ফোনে লগইন করে দোকানের হিসাব দেখতে পারবেন।");
        button("অনুমতি আবার যাচাই করুন", this::routeSignedInUser);
        button("লগআউট", () -> { auth.signOut(); showAuth(); });
    }


    private void showStaffDisabled() {
        base("অ্যাকাউন্ট সাময়িক বন্ধ", "দোকানের মালিক আপনার অ্যাকাউন্টের প্রবেশাধিকার বন্ধ করেছেন।");
        button("আবার যাচাই করুন", this::routeSignedInUser);
        button("লগআউট", () -> { auth.signOut(); showAuth(); });
    }


    private void editStaffPermissions(String uid, String mail) {
        if (!isOwner) return;
        base("কর্মচারীর কাজের অনুমতি", mail == null ? uid : mail);
        String[] keys = {"parties","products","sales","purchases","payments","cashbox","reports","backup"};
        String[] labels = {"কাস্টমার ও সাপ্লায়ার দেখা/যোগ","পণ্য ও স্টক দেখা/পরিবর্তন","বিক্রি করা","পণ্য ক্রয় করা","টাকা গ্রহণ ও পরিশোধ","ক্যাশবক্স ব্যবহার","লেনদেনের তালিকা দেখা","CSV ব্যাকআপ তৈরি"};
        java.util.List<CheckBox> checks = new java.util.ArrayList<>();
        cloud.collection("users").document(uid).get().addOnSuccessListener(doc -> {
            java.util.Map<String,Object> old = (java.util.Map<String,Object>) doc.get("permissions");
            for (int i=0;i<keys.length;i++) {
                CheckBox box = new CheckBox(this); box.setText(labels[i]);
                box.setTextSize(16); box.setChecked(old != null && Boolean.TRUE.equals(old.get(keys[i])));
                page.addView(box); checks.add(box);
            }
            button("অনুমতি সংরক্ষণ", () -> {
                java.util.Map<String,Object> updated = new java.util.HashMap<>();
                for (int i=0;i<keys.length;i++) updated.put(keys[i], checks.get(i).isChecked());
                cloud.collection("users").document(uid).update("permissions", updated)
                    .addOnSuccessListener(v -> { toast("কর্মচারীর অনুমতি সংরক্ষিত হয়েছে"); showStaffMembers(); })
                    .addOnFailureListener(e -> toast("অনুমতি সংরক্ষণ হয়নি: " + e.getLocalizedMessage()));
            });
            button("ফিরে যান", this::showStaffMembers);
        }).addOnFailureListener(e -> { toast("অনুমতি পড়া যায়নি: " + e.getLocalizedMessage()); showStaffMembers(); });
    }

    private void showStaffMembers() {
        if (!isOwner) { toast("শুধু মালিক এই কাজ করতে পারবেন"); return; }
        base("কর্মচারীর অনুমতি", "প্রয়োজনে কর্মচারীর প্রবেশাধিকার চালু বা বন্ধ করুন।");
        cloud.collection("users").whereEqualTo("storeId", storeId)
            .whereEqualTo("role", "staff").get()
            .addOnSuccessListener(snapshot -> {
                if (snapshot.isEmpty()) page.addView(text("এখনো কোনো কর্মচারী অনুমোদিত হয়নি।", 15, false));
                for (com.google.firebase.firestore.DocumentSnapshot doc : snapshot.getDocuments()) {
                    String uid = doc.getId();
                    String mail = doc.getString("email");
                    Boolean active = doc.getBoolean("active");
                    boolean enabled = Boolean.TRUE.equals(active);
                    page.addView(text(mail == null ? uid : mail, 16, true));
                    page.addView(text(enabled ? "অবস্থা: চালু" : "অবস্থা: বন্ধ", 14, false));
                    button("কাজের অনুমতি নির্ধারণ করুন", () -> editStaffPermissions(uid, mail));
                    button(enabled ? "এই কর্মচারীর প্রবেশ বন্ধ করুন" : "এই কর্মচারীর প্রবেশ চালু করুন",
                            () -> setStaffActive(uid, !enabled));
                }
                button("হোমে ফিরুন", this::showHome);
            })
            .addOnFailureListener(e -> { toast("কর্মচারীর তালিকা দেখা যায়নি: " + e.getLocalizedMessage()); showHome(); });
    }

    private void setStaffActive(String uid, boolean active) {
        if (!isOwner) return;
        cloud.collection("users").document(uid).update("active", active)
            .addOnSuccessListener(v -> { toast(active ? "কর্মচারীর প্রবেশ চালু হয়েছে" : "কর্মচারীর প্রবেশ বন্ধ হয়েছে"); showStaffMembers(); })
            .addOnFailureListener(e -> toast("পরিবর্তন করা যায়নি: " + e.getLocalizedMessage()));
    }

    private void showStaffRequests() {
        if (!isOwner) { toast("শুধু মালিক এই কাজ করতে পারবেন"); return; }
        base("কর্মচারীর অনুরোধ", "পরিচিত কর্মচারীকে যাচাই করে অনুমতি দিন।");
        cloud.collection("staffRequests").whereEqualTo("storeId", storeId)
            .whereEqualTo("status", "pending").get()
            .addOnSuccessListener(snapshot -> {
                if (snapshot.isEmpty()) page.addView(text("নতুন কোনো অনুরোধ নেই।", 15, false));
                for (com.google.firebase.firestore.DocumentSnapshot doc : snapshot.getDocuments()) {
                    String uid = doc.getId();
                    String mail = doc.getString("email");
                    page.addView(text("ইমেইল: " + (mail == null ? "—" : mail), 16, true));
                    page.addView(text("কর্মচারী UID: " + uid, 11, false));
                    button("এই কর্মচারীকে অনুমতি দিন", () -> approveStaff(uid, mail));
                }
                button("হোমে ফিরুন", this::showHome);
            })
            .addOnFailureListener(e -> { toast("অনুরোধ দেখা যায়নি: " + e.getLocalizedMessage()); showHome(); });
    }

    private void approveStaff(String uid, String mail) {
        if (!isOwner) return;
        java.util.Map<String,Object> profile = new java.util.HashMap<>();
        profile.put("email", mail); profile.put("role", "staff");
        profile.put("storeId", storeId); profile.put("active", true);
        profile.put("approvedBy", auth.getCurrentUser().getUid());
        java.util.Map<String,Object> permissions = new java.util.HashMap<>();
        permissions.put("parties", false); permissions.put("products", false);
        permissions.put("sales", false); permissions.put("purchases", false);
        permissions.put("payments", false); permissions.put("cashbox", false);
        permissions.put("reports", false); permissions.put("backup", false);
        profile.put("permissions", permissions);
        profile.put("createdAt", System.currentTimeMillis());
        cloud.collection("users").document(uid).set(profile)
            .addOnSuccessListener(v -> cloud.collection("staffRequests").document(uid)
                .update("status", "approved", "reviewedAt", System.currentTimeMillis())
                .addOnSuccessListener(done -> { toast("কর্মচারী অনুমোদিত হয়েছে"); showStaffRequests(); })
                .addOnFailureListener(e -> toast("অনুমতি সংরক্ষণে সমস্যা: " + e.getLocalizedMessage())))
            .addOnFailureListener(e -> toast("কর্মচারী অনুমোদন হয়নি: " + e.getLocalizedMessage()));
    }

    private boolean can(String permission) {
        return isOwner || Boolean.TRUE.equals(staffPermissions.get(permission));
    }


    private void showBackupEmailSettings() {
        if (!isOwner || auth.getCurrentUser() == null) { toast("শুধু মালিক এই কাজ করতে পারবেন"); return; }
        base("ব্যাকআপ ইমেইল", "এই ইমেইলটি মালিকের ব্যাকআপ যোগাযোগের জন্য রাখা হবে; লগইন ইমেইল বদলাবে না।");
        EditText backup = field("নতুন ব্যাকআপ ইমেইল", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        EditText ownerPassword = field("নিশ্চিত করতে মালিকের বর্তমান পাসওয়ার্ড", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        cloud.collection("users").document(storeId).get().addOnSuccessListener(doc -> {
            String current = doc.getString("backupEmail");
            if (current != null) backup.setText(current);
        });
        button("ব্যাকআপ ইমেইল সংরক্ষণ", () -> {
            String address = backup.getText().toString().trim();
            String pass = ownerPassword.getText().toString();
            if (!address.matches("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$") || pass.isEmpty()) {
                toast("সঠিক ইমেইল ও বর্তমান পাসওয়ার্ড দিন"); return;
            }
            String loginEmail = auth.getCurrentUser().getEmail();
            if (loginEmail == null) { toast("লগইন ইমেইল পাওয়া যায়নি"); return; }
            com.google.firebase.auth.AuthCredential credential =
                com.google.firebase.auth.EmailAuthProvider.getCredential(loginEmail, pass);
            auth.getCurrentUser().reauthenticate(credential)
                .addOnSuccessListener(v -> cloud.collection("users").document(storeId)
                    .update("backupEmail", address, "backupEmailUpdatedAt", System.currentTimeMillis())
                    .addOnSuccessListener(done -> { toast("ব্যাকআপ ইমেইল সংরক্ষিত হয়েছে"); showHome(); })
                    .addOnFailureListener(e -> toast("ইমেইল সংরক্ষণ হয়নি: " + e.getLocalizedMessage())))
                .addOnFailureListener(e -> toast("পাসওয়ার্ড যাচাই হয়নি: " + e.getLocalizedMessage()));
        });
        button("ফিরে যান", this::showHome);
    }

    private void showHome() {
        base("Shop Management\nদোকান ব্যবস্থাপনা", "দোকানের হিসাব • অফলাইনে স্থানীয়ভাবে সংরক্ষণ");
        double[] outstanding = ledger.getOutstandingTotals(storeId);
        TextView receivable = text("মোট পাবো: ৳" + String.format(Locale.US, "%.2f", outstanding[0]), 20, true);
        receivable.setTextColor(0xFFC62828); page.addView(receivable);
        TextView payable = text("মোট দেবো: ৳" + String.format(Locale.US, "%.2f", outstanding[1]), 20, true);
        payable.setTextColor(0xFF2E7D32); page.addView(payable);
        if (isOwner) {
            button("মালিকের ব্যাকআপ ইমেইল পরিবর্তন", this::showBackupEmailSettings);
            page.addView(text("দোকানের কর্মচারী কোড (এই কোড কর্মচারীকে দিন):", 14, true));
            page.addView(text(storeId, 12, false));
            button("কর্মচারীর অনুরোধ দেখুন / অনুমতি দিন", this::showStaffRequests);
            button("অনুমোদিত কর্মচারীর অনুমতি নিয়ন্ত্রণ", this::showStaffMembers);
        }
        if (can("parties")) {
            button("কাস্টমার তালিকা", () -> showParties("CUSTOMER"));
            button("＋ নতুন কাস্টমার", () -> showPartyForm("CUSTOMER"));
            button("সাপ্লায়ার তালিকা", () -> showParties("SUPPLIER"));
            button("＋ নতুন সাপ্লায়ার", () -> showPartyForm("SUPPLIER"));
        }
        if (can("products")) {
            button("পণ্যের তালিকা ও স্টক", this::showProducts);
            button("＋ নতুন পণ্য যোগ", this::showProductForm);
        }
        if (can("sales")) button("＋ কাস্টমারের কাছে বিক্রি", () -> showTransactionForm("SALE"));
        if (can("purchases")) button("＋ সাপ্লায়ারের কাছ থেকে ক্রয়", () -> showTransactionForm("PURCHASE"));
        if (can("payments")) button("কাস্টমারের টাকা গ্রহণ / সাপ্লায়ারকে পরিশোধ", this::showPaymentForm);
        if (can("reports")) button("লেনদেনের তালিকা", this::showTransactionHistory);
        if (can("cashbox")) button("ক্যাশবক্স • দৈনিক নগদ হিসাব", this::showCashbox);
        if (isOwner || can("backup")) button("হিসাবের ব্যাকআপ CSV ফাইল তৈরি", this::createCsvBackup);
        page.addView(text("টাকা ও পয়সাসহ দশমিক অঙ্ক রাখা যাবে। এই পর্যায়ে কাস্টমার/সাপ্লায়ারের নাম, ফোন, ঠিকানা ও প্রারম্ভিক ব্যালেন্স ফোনে সংরক্ষণ হয়। ক্লাউড সিঙ্ক, বিক্রি, ক্রয়, স্টক ও ক্যাশবক্স এখনো সম্পূর্ণ হয়নি।", 13, false));
        button("লগআউট", () -> { auth.signOut(); storeId = null; showAuth(); });
        if (suppressNextHomeSync) suppressNextHomeSync = false;
        else syncCloudLedger();
    }


    private boolean canReadCloudCollection(String collection) {
        if (isOwner) return true;
        if ("parties".equals(collection))
            return can("parties") || can("sales") || can("purchases") || can("payments") || can("reports");
        if ("products".equals(collection))
            return can("products") || can("sales") || can("purchases") || can("reports");
        if ("transactions".equals(collection))
            return can("sales") || can("purchases") || can("reports");
        if ("partyPayments".equals(collection)) return can("payments") || can("reports");
        if ("cashEntries".equals(collection)) return can("cashbox") || can("reports");
        return false;
    }

    private boolean canWriteCloudDocument(String collection, java.util.Map<String,Object> data) {
        if (isOwner) return true;
        if ("parties".equals(collection)) return can("parties");
        if ("products".equals(collection)) return can("products") || can("sales") || can("purchases");
        if ("transactions".equals(collection)) {
            String type = String.valueOf(data.get("type"));
            return "SALE".equals(type) ? can("sales") : ("PURCHASE".equals(type) && can("purchases"));
        }
        if ("partyPayments".equals(collection)) return can("payments");
        if ("cashEntries".equals(collection)) return can("cashbox");
        return false;
    }

    private void syncCloudLedger() {
        if (cloudSyncInProgress || auth == null || auth.getCurrentUser() == null
                || storeId == null || storeId.trim().isEmpty()) return;
        cloudSyncInProgress = true;
        String[] collections = {"parties", "products", "transactions", "partyPayments", "cashEntries"};
        syncUploadCollection(collections, 0, () ->
                syncDownloadCollection(collections, 0, () -> {
                    cloudSyncInProgress = false;
                    suppressNextHomeSync = true;
                    showHome();
                }));
    }

    private void syncUploadCollection(String[] collections, int index, Runnable done) {
        if (index >= collections.length) { done.run(); return; }
        String collection = collections[index];
        java.util.Map<String, java.util.List<java.util.Map<String,Object>>> pending =
                ledger.getPendingCloudDocuments(storeId);
        java.util.List<java.util.Map<String,Object>> docs = pending.get(collection);
        java.util.List<java.util.Map<String,Object>> permitted = new java.util.ArrayList<>();
        if (docs != null) for (java.util.Map<String,Object> doc : docs)
            if (canWriteCloudDocument(collection, doc)) permitted.add(doc);
        syncUploadChunk(collection, permitted, 0, () ->
                syncUploadCollection(collections, index + 1, done));
    }

    private void syncUploadChunk(String collection,
            java.util.List<java.util.Map<String,Object>> docs, int offset, Runnable done) {
        if (offset >= docs.size()) { done.run(); return; }
        int end = Math.min(offset + 400, docs.size());
        com.google.firebase.firestore.WriteBatch batch = cloud.batch();
        for (int i = offset; i < end; i++) {
            java.util.Map<String,Object> doc = docs.get(i);
            String id = String.valueOf(doc.get("id"));
            batch.set(cloud.collection("stores").document(storeId)
                    .collection(collection).document(id), doc);
        }
        batch.commit().addOnSuccessListener(v -> {
            for (int i = offset; i < end; i++)
                ledger.markCloudDocumentSynced(collection, String.valueOf(docs.get(i).get("id")));
            syncUploadChunk(collection, docs, end, done);
        }).addOnFailureListener(e -> failCloudSync("ক্লাউডে হিসাব পাঠানো যায়নি", e));
    }

    private void syncDownloadCollection(String[] collections, int index, Runnable done) {
        if (index >= collections.length) { done.run(); return; }
        String collection = collections[index];
        if (!canReadCloudCollection(collection)) {
            syncDownloadCollection(collections, index + 1, done);
            return;
        }
        cloud.collection("stores").document(storeId).collection(collection).get()
            .addOnSuccessListener(snapshot -> {
                for (com.google.firebase.firestore.DocumentSnapshot doc : snapshot.getDocuments()) {
                    java.util.Map<String,Object> data = new java.util.HashMap<>(doc.getData());
                    if (data != null) {
                        if (!data.containsKey("id")) data.put("id", doc.getId());
                        ledger.applyCloudDocument(collection, data);
                    }
                }
                syncDownloadCollection(collections, index + 1, done);
            })
            .addOnFailureListener(e -> failCloudSync("অন্য ফোনের হিসাব আনা যায়নি", e));
    }

    private void failCloudSync(String message, Exception error) {
        cloudSyncInProgress = false;
        String detail = error == null ? "অজানা সমস্যা" : error.getClass().getSimpleName()
                + ": " + String.valueOf(error.getLocalizedMessage());
        toast(message + " — " + detail + "। ইন্টারনেট ফিরে এলে আবার চেষ্টা করুন।");
    }

    private void showPartyForm(String type) {
        boolean customer = "CUSTOMER".equals(type);
        base(customer ? "নতুন কাস্টমার" : "নতুন সাপ্লায়ার", "প্রারম্ভিক পাওনা/দেনা থাকলে লিখুন; না থাকলে ০ দিন।");
        EditText name = field("নাম (অবশ্যই দিতে হবে)", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        EditText phone = field("মোবাইল নম্বর", InputType.TYPE_CLASS_PHONE);
        EditText address = field("ঠিকানা", InputType.TYPE_CLASS_TEXT);
        EditText balance = field("প্রারম্ভিক টাকা (যেমন 125.50)", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        balance.setText("0");
        button("সংরক্ষণ", () -> {
            String n = name.getText().toString().trim();
            if (n.isEmpty()) { toast("নাম লিখুন"); return; }
            double amount;
            try { amount = Double.parseDouble(balance.getText().toString().trim()); }
            catch (Exception ex) { toast("টাকার অঙ্ক সঠিকভাবে লিখুন"); return; }
            if (amount < 0) { toast("ঋণাত্মক অঙ্ক দেবেন না"); return; }
            long now = System.currentTimeMillis();
            long saved = ledger.saveParty(UUID.randomUUID().toString(), storeId, type, n,
                    phone.getText().toString().trim(), address.getText().toString().trim(), amount, now);
            if (saved == -1) toast("সংরক্ষণ হয়নি, আবার চেষ্টা করুন");
            else { toast(customer ? "কাস্টমার সংরক্ষিত হয়েছে" : "সাপ্লায়ার সংরক্ষিত হয়েছে"); showParties(type); }
        });
        button("ফিরে যান", this::showHome);
    }

    private void showParties(String type) {
        boolean customer = "CUSTOMER".equals(type);
        base(customer ? "কাস্টমার তালিকা" : "সাপ্লায়ার তালিকা", "এই তালিকা শুধু এই ফোনে সংরক্ষিত তথ্য দেখায়।");
        java.util.List<LedgerDatabase.Party> parties = ledger.getParties(storeId, type);
        if (parties.isEmpty()) page.addView(text("এখনো কোনো নাম যোগ করা হয়নি।", 16, false));
        for (LedgerDatabase.Party p : parties) {
            page.addView(text(p.name, 18, true));
            page.addView(text((p.phone == null || p.phone.isEmpty() ? "ফোন দেওয়া হয়নি" : p.phone)
                    + "  •  বর্তমান বকেয়া: ৳" + String.format(Locale.US, "%.2f", ledger.getPartyOutstanding(storeId, p.id, type)), 14, false));
            if (p.address != null && !p.address.isEmpty()) page.addView(text(p.address, 13, false));
            String phone = p.phone == null ? "" : p.phone.replaceAll("[^0-9]", "");
            double due = ledger.getPartyOutstanding(storeId, p.id, type);
            if (due > 0.000001 && phone.length() >= 10) {
                button("WhatsApp-এ বকেয়ার বার্তা পাঠান", () -> sendWhatsAppReminder(phone, p.name, due, customer));
            }
            TextView line = text("────────────────────────", 12, false); page.addView(line);
        }
        button(customer ? "＋ নতুন কাস্টমার" : "＋ নতুন সাপ্লায়ার", () -> showPartyForm(type));
        button("হোমে ফিরুন", this::showHome);
    }


    private void sendWhatsAppReminder(String phone, String partyName, double due, boolean customer) {
        String number = phone;
        if (number.startsWith("0")) number = "88" + number;
        else if (number.startsWith("1")) number = "880" + number;
        String message = customer
            ? "আসসালামু আলাইকুম " + partyName + ", আপনার কাছে আমাদের দোকানের বকেয়া " + String.format(Locale.US, "%.2f", due) + " টাকা। সুবিধামতো পরিশোধ করার অনুরোধ রইল। ধন্যবাদ।"
            : "আসসালামু আলাইকুম " + partyName + ", আমাদের হিসাব অনুযায়ী আপনার কাছে আমাদের পাওনা/দেনা " + String.format(Locale.US, "%.2f", due) + " টাকা। অনুগ্রহ করে হিসাবটি মিলিয়ে জানাবেন। ধন্যবাদ।";
        try {
            Uri link = Uri.parse("https://wa.me/" + number + "?text=" + Uri.encode(message));
            startActivity(new Intent(Intent.ACTION_VIEW, link));
        } catch (Exception e) {
            toast("WhatsApp বার্তা খোলা যায়নি: " + e.getLocalizedMessage());
        }
    }

    private void scanBarcodeInto(EditText target) {
        GmsBarcodeScanning.getClient(this).startScan()
            .addOnSuccessListener(barcode -> {
                String value = barcode.getRawValue();
                if (value != null && !value.trim().isEmpty()) {
                    target.setText(value.trim());
                    toast("বারকোড পাওয়া গেছে");
                } else {
                    toast("বারকোড পড়া যায়নি, আবার চেষ্টা করুন");
                }
            })
            .addOnCanceledListener(() -> toast("বারকোড স্ক্যান বাতিল হয়েছে"))
            .addOnFailureListener(e -> toast("স্ক্যান চালু হয়নি: " + e.getLocalizedMessage()));
    }

    private void showProductForm() {
        base("নতুন পণ্য", "পণ্যের নাম, দাম ও বর্তমান স্টক লিখুন।");
        EditText name = field("পণ্যের নাম", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        EditText barcode = field("বারকোড (ঐচ্ছিক)", InputType.TYPE_CLASS_TEXT);
        button("📷 ক্যামেরা দিয়ে বারকোড স্ক্যান", () -> scanBarcodeInto(barcode));
        EditText unit = field("একক (পিস/কেজি/লিটার)", InputType.TYPE_CLASS_TEXT);
        unit.setText("পিস");
        EditText purchase = field("ক্রয় মূল্য (যেমন 45.50)", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText sale = field("বিক্রয় মূল্য (যেমন 55.00)", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText stock = field("বর্তমান স্টক", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        purchase.setText("0"); sale.setText("0"); stock.setText("0");
        button("পণ্য সংরক্ষণ", () -> {
            String n = name.getText().toString().trim();
            if (n.isEmpty()) { toast("পণ্যের নাম লিখুন"); return; }
            try {
                double pp = Double.parseDouble(purchase.getText().toString().trim());
                double sp = Double.parseDouble(sale.getText().toString().trim());
                double qty = Double.parseDouble(stock.getText().toString().trim());
                if (pp < 0 || sp < 0 || qty < 0) { toast("ঋণাত্মক অঙ্ক দেওয়া যাবে না"); return; }
                long now = System.currentTimeMillis();
                long saved = ledger.saveProduct(UUID.randomUUID().toString(), storeId, n,
                        barcode.getText().toString().trim(),
                        unit.getText().toString().trim().isEmpty() ? "পিস" : unit.getText().toString().trim(),
                        pp, sp, qty, now);
                if (saved == -1) toast("পণ্য সংরক্ষণ হয়নি");
                else { toast("পণ্য সংরক্ষিত হয়েছে"); showProducts(); }
            } catch (Exception ex) { toast("দাম ও স্টকের অঙ্ক সঠিকভাবে লিখুন"); }
        });
        button("ফিরে যান", this::showHome);
    }

    private void showProducts() {
        base("পণ্যের তালিকা", "এই ফোনে সংরক্ষিত পণ্য ও স্টক");
        java.util.List<LedgerDatabase.Product> products = ledger.getProducts(storeId);
        if (products.isEmpty()) page.addView(text("এখনো কোনো পণ্য যোগ করা হয়নি।", 16, false));
        for (LedgerDatabase.Product p : products) {
            page.addView(text(p.name, 18, true));
            page.addView(text("স্টক: " + String.format(Locale.US, "%.2f", p.stock) + " " + p.unit
                    + "  •  ক্রয়: ৳" + String.format(Locale.US, "%.2f", p.purchasePrice)
                    + "  •  বিক্রয়: ৳" + String.format(Locale.US, "%.2f", p.salePrice), 14, false));
            if (p.barcode != null && !p.barcode.isEmpty()) page.addView(text("বারকোড: " + p.barcode, 13, false));
            page.addView(text("────────────────────────", 12, false));
        }
        button("＋ নতুন পণ্য", this::showProductForm);
        button("হোমে ফিরুন", this::showHome);
    }




    private void showPaymentForm() {
        base("টাকা গ্রহণ / পরিশোধ", "কাস্টমারের কাছ থেকে টাকা পেলে গ্রহণ, সাপ্লায়ারকে দিলে পরিশোধ নির্বাচন করুন।");
        Spinner typeSpinner = new Spinner(this);
        String[] types = new String[]{"CUSTOMER", "SUPPLIER"};
        typeSpinner.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item,
                new String[]{"কাস্টমারের কাছ থেকে গ্রহণ", "সাপ্লায়ারকে পরিশোধ"}));
        page.addView(typeSpinner);
        LinearLayout holder = new LinearLayout(this);
        holder.setOrientation(LinearLayout.VERTICAL);
        page.addView(holder);
        final Spinner[] partySpinner = new Spinner[1];
        final java.util.List<LedgerDatabase.Party>[] partyLists = new java.util.List[]{new java.util.ArrayList<LedgerDatabase.Party>()};
        Runnable loadParties = () -> {
            holder.removeAllViews();
            String partyType = types[typeSpinner.getSelectedItemPosition()];
            partyLists[0] = ledger.getParties(storeId, partyType);
            if (partyLists[0].isEmpty()) {
                holder.addView(text("এই তালিকায় কোনো নাম নেই। আগে নাম যোগ করুন।", 14, false));
                return;
            }
            partySpinner[0] = new Spinner(this);
            java.util.List<String> labels = new java.util.ArrayList<>();
            for (LedgerDatabase.Party p : partyLists[0]) {
                double due = ledger.getPartyOutstanding(storeId, p.id, partyType);
                labels.add(p.name + " • বকেয়া ৳" + String.format(Locale.US, "%.2f", due));
            }
            partySpinner[0].setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item, labels));
            holder.addView(partySpinner[0]);
        };
        typeSpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> parent, android.view.View view, int position, long id) { loadParties.run(); }
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) {}
        });
        loadParties.run();
        EditText amount = field("টাকার পরিমাণ", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText note = field("বিবরণ (ঐচ্ছিক)", InputType.TYPE_CLASS_TEXT);
        button("সংরক্ষণ", () -> {
            try {
                if (partySpinner[0] == null || partyLists[0].isEmpty()) {
                    toast("আগে কাস্টমার বা সাপ্লায়ার যোগ করুন"); return;
                }
                double value = Double.parseDouble(amount.getText().toString().trim());
                String partyType = types[typeSpinner.getSelectedItemPosition()];
                LedgerDatabase.Party party = partyLists[0].get(partySpinner[0].getSelectedItemPosition());
                ledger.savePartyPayment(UUID.randomUUID().toString(), storeId, party.id, partyType,
                        value, note.getText().toString().trim(), System.currentTimeMillis());
                toast("টাকা গ্রহণ/পরিশোধের হিসাব সংরক্ষিত হয়েছে");
                showHome();
            } catch (Exception e) {
                toast(e.getMessage() == null ? "সংরক্ষণ হয়নি" : e.getMessage());
            }
        });
        button("হোমে ফিরুন", this::showHome);
    }

    private void showTransactionHistory() {
        base("লেনদেনের তালিকা", "সর্বশেষ ৫০টি বিক্রি ও ক্রয়ের হিসাব");
        java.util.List<LedgerDatabase.LedgerTransaction> items = ledger.getRecentTransactions(storeId, 50);
        if (items.isEmpty()) page.addView(text("এখনো কোনো লেনদেন নেই।", 15, false));
        java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat("dd-MM-yyyy HH:mm", java.util.Locale.getDefault());
        for (LedgerDatabase.LedgerTransaction t : items) {
            boolean sale = "SALE".equals(t.type);
            page.addView(text((sale ? "বিক্রি • " : "ক্রয় • ") + t.partyName, 17, true));
            page.addView(text(t.productName + " × " + String.format(Locale.US, "%.2f", t.quantity), 14, false));
            page.addView(text("মোট ৳" + String.format(Locale.US, "%.2f", t.total)
                    + "  |  পরিশোধ ৳" + String.format(Locale.US, "%.2f", t.paid)
                    + "  |  বাকি ৳" + String.format(Locale.US, "%.2f", t.total-t.paid), 14, false));
            page.addView(text(fmt.format(new java.util.Date(t.occurredAt)), 12, false));
            page.addView(text("────────────────────────", 12, false));
        }
        button("হোমে ফিরুন", this::showHome);
    }


    private static final class TransactionInput {
        Spinner product;
        EditText quantity;
        EditText price;
    }

    private void showTransactionForm(String type) {
        boolean sale = "SALE".equals(type);
        java.util.List<LedgerDatabase.Party> parties = ledger.getParties(storeId, sale ? "CUSTOMER" : "SUPPLIER");
        java.util.List<LedgerDatabase.Product> products = ledger.getProducts(storeId);
        base(sale ? "কাস্টমারের কাছে বিক্রি" : "সাপ্লায়ারের কাছ থেকে ক্রয়",
                "একটি চালানে একাধিক পণ্য যোগ করতে পারবেন; স্টক স্বয়ংক্রিয়ভাবে বদলাবে।");
        if (parties.isEmpty()) {
            page.addView(text(sale ? "আগে একজন কাস্টমার যোগ করুন।" : "আগে একজন সাপ্লায়ার যোগ করুন।", 15, false));
            button(sale ? "কাস্টমার যোগ করুন" : "সাপ্লায়ার যোগ করুন", () -> showPartyForm(sale ? "CUSTOMER" : "SUPPLIER"));
            button("হোমে ফিরুন", this::showHome); return;
        }
        if (products.isEmpty()) {
            page.addView(text("আগে পণ্যের তালিকায় পণ্য যোগ করুন।", 15, false));
            button("পণ্য যোগ করুন", this::showProductForm); button("হোমে ফিরুন", this::showHome); return;
        }
        Spinner partySpinner = new Spinner(this);
        java.util.List<String> partyNames = new java.util.ArrayList<>();
        for (LedgerDatabase.Party p : parties) partyNames.add(p.name + (p.phone == null || p.phone.isEmpty() ? "" : " • " + p.phone));
        partySpinner.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item, partyNames));
        page.addView(text(sale ? "কাস্টমার নির্বাচন" : "সাপ্লায়ার নির্বাচন", 14, true));
        page.addView(partySpinner);

        java.util.List<String> productNames = new java.util.ArrayList<>();
        for (LedgerDatabase.Product p : products)
            productNames.add(p.name + " • স্টক " + String.format(Locale.US, "%.2f", p.stock));
        java.util.List<TransactionInput> inputs = new java.util.ArrayList<>();
        LinearLayout linesBox = new LinearLayout(this);
        linesBox.setOrientation(LinearLayout.VERTICAL);
        page.addView(linesBox);
        Runnable addLine = () -> {
            TransactionInput input = new TransactionInput();
            TextView label = text("পণ্য " + (inputs.size()+1), 14, true);
            linesBox.addView(label);
            input.product = new Spinner(this);
            input.product.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item, productNames));
            linesBox.addView(input.product);
            input.quantity = new EditText(this); input.quantity.setSingleLine(true); input.quantity.setHint("পরিমাণ");
            input.quantity.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
            input.quantity.setText("1"); linesBox.addView(input.quantity);
            input.price = new EditText(this); input.price.setSingleLine(true);
            input.price.setHint(sale ? "প্রতি এককের বিক্রয় মূল্য" : "প্রতি এককের ক্রয় মূল্য");
            input.price.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
            LedgerDatabase.Product first = products.get(0);
            input.price.setText(String.format(Locale.US, "%.2f", sale ? first.salePrice : first.purchasePrice));
            input.product.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
                @Override public void onItemSelected(android.widget.AdapterView<?> parent, android.view.View view, int position, long id) {
                    LedgerDatabase.Product p = products.get(position);
                    input.price.setText(String.format(Locale.US, "%.2f", sale ? p.salePrice : p.purchasePrice));
                }
                @Override public void onNothingSelected(android.widget.AdapterView<?> parent) {}
            });
            linesBox.addView(input.price);
            inputs.add(input);
        };
        addLine.run();
        button("＋ আরেকটি পণ্য যোগ", () -> addLine.run());
        EditText paid = field("এখন কত টাকা দিল/নিল", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        paid.setText("0");
        EditText note = field("নোট (ঐচ্ছিক)", InputType.TYPE_CLASS_TEXT);
        button("লেনদেন সংরক্ষণ", () -> {
            try {
                java.util.List<LedgerDatabase.TransactionLine> lines = new java.util.ArrayList<>();
                double total = 0;
                for (TransactionInput input : inputs) {
                    LedgerDatabase.Product p = products.get(input.product.getSelectedItemPosition());
                    double qty = Double.parseDouble(input.quantity.getText().toString().trim());
                    double unitPrice = Double.parseDouble(input.price.getText().toString().trim());
                    if (qty <= 0 || unitPrice < 0) { toast("প্রতিটি পণ্যের পরিমাণ ও দাম সঠিক দিন"); return; }
                    lines.add(new LedgerDatabase.TransactionLine(p.id, p.name, qty, unitPrice));
                    total += qty * unitPrice;
                }
                double paidAmount = Double.parseDouble(paid.getText().toString().trim());
                if (paidAmount < 0 || paidAmount > total) { toast("পরিশোধের অঙ্ক মোট টাকার মধ্যে দিন"); return; }
                LedgerDatabase.Party party = parties.get(partySpinner.getSelectedItemPosition());
                ledger.saveMultiTransaction(UUID.randomUUID().toString(), storeId, party.id, type,
                        lines, paidAmount, note.getText().toString().trim(), System.currentTimeMillis());
                toast("লেনদেন সংরক্ষিত • মোট ৳" + String.format(Locale.US, "%.2f", total)
                        + " • বাকি ৳" + String.format(Locale.US, "%.2f", total-paidAmount));
                showHome();
            } catch (Exception ex) { toast(ex.getMessage() == null ? "লেনদেন সংরক্ষণ হয়নি" : ex.getMessage()); }
        });
        button("হোমে ফিরুন", this::showHome);
    }

    private void showCashbox() {
        base("ক্যাশবক্স", "আজকের নগদ বিক্রি, নগদ ক্রয় ও খরচের হিসাব");
        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.set(java.util.Calendar.HOUR_OF_DAY, 0); cal.set(java.util.Calendar.MINUTE, 0);
        cal.set(java.util.Calendar.SECOND, 0); cal.set(java.util.Calendar.MILLISECOND, 0);
        long start = cal.getTimeInMillis(); cal.add(java.util.Calendar.DAY_OF_MONTH, 1);
        double[] sums = ledger.getTodayCashSummary(storeId, start, cal.getTimeInMillis());
        page.addView(text("আজকের ক্যাশ বিক্রি: ৳" + String.format(Locale.US, "%.2f", sums[0]), 18, true));
        page.addView(text("আজকের ক্যাশ কেনা: ৳" + String.format(Locale.US, "%.2f", sums[1]), 18, true));
        page.addView(text("আজকের খরচ: ৳" + String.format(Locale.US, "%.2f", sums[2]), 18, true));
        page.addView(text("নগদ নেট: ৳" + String.format(Locale.US, "%.2f", sums[0]-sums[1]-sums[2]), 20, true));
        button("＋ ক্যাশ বিক্রি লিখুন", () -> showCashEntryForm("CASH_SALE"));
        button("＋ ক্যাশ কেনা লিখুন", () -> showCashEntryForm("CASH_PURCHASE"));
        button("＋ খরচ লিখুন", () -> showCashEntryForm("EXPENSE"));
        page.addView(text("সর্বশেষ নগদ এন্ট্রি", 17, true));
        java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat("dd-MM-yyyy HH:mm", java.util.Locale.getDefault());
        java.util.List<LedgerDatabase.CashEntry> entries = ledger.getRecentCashEntries(storeId, 30);
        if (entries.isEmpty()) page.addView(text("এখনো কোনো নগদ এন্ট্রি নেই।", 14, false));
        for (LedgerDatabase.CashEntry entry : entries) {
            String label = "CASH_SALE".equals(entry.type) ? "ক্যাশ বিক্রি" :
                    ("CASH_PURCHASE".equals(entry.type) ? "ক্যাশ কেনা" : "খরচ");
            page.addView(text(label + " • ৳" + String.format(Locale.US, "%.2f", entry.amount), 16, true));
            if (entry.note != null && !entry.note.isEmpty()) page.addView(text(entry.note, 13, false));
            page.addView(text(fmt.format(new java.util.Date(entry.occurredAt)), 12, false));
        }
        button("হোমে ফিরুন", this::showHome);
    }

    private void showCashEntryForm(String type) {
        String title = "CASH_SALE".equals(type) ? "ক্যাশ বিক্রি" :
                ("CASH_PURCHASE".equals(type) ? "ক্যাশ কেনা" : "দৈনিক খরচ");
        base(title, "এই এন্ট্রি ক্যাশবক্সে স্থানীয়ভাবে সংরক্ষিত হবে।");
        EditText amount = field("টাকার পরিমাণ", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText note = field("বিবরণ (ঐচ্ছিক)", InputType.TYPE_CLASS_TEXT);
        button("সংরক্ষণ", () -> {
            try {
                double value = Double.parseDouble(amount.getText().toString().trim());
                if (value <= 0) { toast("টাকার অঙ্ক শূন্যের বেশি দিন"); return; }
                ledger.saveCashEntry(UUID.randomUUID().toString(), storeId, type, value,
                        note.getText().toString().trim(), System.currentTimeMillis());
                toast("ক্যাশবক্সে সংরক্ষিত হয়েছে");
                showCashbox();
            } catch (Exception e) {
                toast(e.getMessage() == null ? "সংরক্ষণ হয়নি" : e.getMessage());
            }
        });
        button("ফিরে যান", this::showCashbox);
    }


    private void createCsvBackup() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("text/csv");
        intent.putExtra(Intent.EXTRA_TITLE, "bakir-khata-backup-" +
                new java.text.SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(new java.util.Date()) + ".csv");
        startActivityForResult(intent, REQUEST_EXPORT_CSV);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_EXPORT_CSV && resultCode == RESULT_OK && data != null) {
            Uri uri = data.getData();
            if (uri == null) { toast("ফাইলের জায়গা নির্বাচন হয়নি"); return; }
            try (OutputStream stream = getContentResolver().openOutputStream(uri)) {
                if (stream == null) throw new java.io.IOException("ফাইল খোলা যায়নি");
                stream.write(ledger.exportCsv(storeId).getBytes(StandardCharsets.UTF_8));
                stream.flush();
                toast("ব্যাকআপ CSV ফাইল তৈরি হয়েছে। নিরাপদ জায়গায় রেখে দিন।");
            } catch (Exception e) {
                toast("ব্যাকআপ তৈরি হয়নি: " + e.getLocalizedMessage());
            }
        }
    }

    private void toast(String value) { Toast.makeText(this, value, Toast.LENGTH_LONG).show(); }
    private void showMessage(String message) { base("Shop Management\nদোকান ব্যবস্থাপনা", message); }
}
