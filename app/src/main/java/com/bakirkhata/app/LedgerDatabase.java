package com.bakirkhata.app;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

/** Offline-first local database for the shop ledger. */
public final class LedgerDatabase extends SQLiteOpenHelper {
    private static final String DB_NAME = "bakir_khata.db";
    private static final int DB_VERSION = 2;

    public LedgerDatabase(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE parties (" +
                "id TEXT PRIMARY KEY, store_id TEXT NOT NULL, type TEXT NOT NULL CHECK(type IN ('CUSTOMER','SUPPLIER'))," +
                "name TEXT NOT NULL, phone TEXT, address TEXT, opening_balance REAL NOT NULL DEFAULT 0," +
                "created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL, sync_state TEXT NOT NULL DEFAULT 'PENDING')");
        db.execSQL("CREATE INDEX idx_parties_store_type ON parties(store_id,type,name)");

        db.execSQL("CREATE TABLE products (" +
                "id TEXT PRIMARY KEY, store_id TEXT NOT NULL, name TEXT NOT NULL, barcode TEXT," +
                "unit TEXT NOT NULL DEFAULT 'পিস', purchase_price REAL NOT NULL DEFAULT 0," +
                "sale_price REAL NOT NULL DEFAULT 0, stock REAL NOT NULL DEFAULT 0," +
                "created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL, sync_state TEXT NOT NULL DEFAULT 'PENDING')");
        db.execSQL("CREATE INDEX idx_products_store_name ON products(store_id,name)");
        db.execSQL("CREATE INDEX idx_products_barcode ON products(store_id,barcode)");

        db.execSQL("CREATE TABLE transactions (" +
                "id TEXT PRIMARY KEY, store_id TEXT NOT NULL, party_id TEXT, type TEXT NOT NULL," +
                "total REAL NOT NULL DEFAULT 0, paid REAL NOT NULL DEFAULT 0, note TEXT," +
                "occurred_at INTEGER NOT NULL, created_at INTEGER NOT NULL, sync_state TEXT NOT NULL DEFAULT 'PENDING')");
        db.execSQL("CREATE INDEX idx_transactions_store_date ON transactions(store_id,occurred_at)");
        db.execSQL("CREATE INDEX idx_transactions_party ON transactions(party_id,occurred_at)");

        db.execSQL("CREATE TABLE transaction_items (" +
                "id TEXT PRIMARY KEY, transaction_id TEXT NOT NULL, product_id TEXT NOT NULL," +
                "product_name TEXT NOT NULL, quantity REAL NOT NULL, unit_price REAL NOT NULL," +
                "line_total REAL NOT NULL, FOREIGN KEY(transaction_id) REFERENCES transactions(id) ON DELETE CASCADE)");
        db.execSQL("CREATE INDEX idx_items_transaction ON transaction_items(transaction_id)");

        db.execSQL("CREATE TABLE cash_entries (" +
                "id TEXT PRIMARY KEY, store_id TEXT NOT NULL, type TEXT NOT NULL," +
                "amount REAL NOT NULL, note TEXT, occurred_at INTEGER NOT NULL," +
                "created_at INTEGER NOT NULL, sync_state TEXT NOT NULL DEFAULT 'PENDING')");
        createPaymentsTable(db);
    }

    private void createPaymentsTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS party_payments (" +
                "id TEXT PRIMARY KEY, store_id TEXT NOT NULL, party_id TEXT NOT NULL," +
                "party_type TEXT NOT NULL CHECK(party_type IN ('CUSTOMER','SUPPLIER'))," +
                "amount REAL NOT NULL CHECK(amount > 0), note TEXT, occurred_at INTEGER NOT NULL," +
                "created_at INTEGER NOT NULL, sync_state TEXT NOT NULL DEFAULT 'PENDING')");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_party_payments_store_date ON party_payments(store_id,occurred_at)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_party_payments_party ON party_payments(party_id,occurred_at)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) createPaymentsTable(db);
    }

    public long saveParty(String id, String storeId, String type, String name,
                          String phone, String address, double openingBalance, long now) {
        if (!"CUSTOMER".equals(type) && !"SUPPLIER".equals(type)) {
            throw new IllegalArgumentException("Party type must be CUSTOMER or SUPPLIER");
        }
        ContentValues values = new ContentValues();
        values.put("id", id);
        values.put("store_id", storeId);
        values.put("type", type);
        values.put("name", name.trim());
        values.put("phone", phone);
        values.put("address", address);
        values.put("opening_balance", openingBalance);
        values.put("updated_at", now);
        values.put("sync_state", "PENDING");

        SQLiteDatabase database = getWritableDatabase();
        try (Cursor existing = database.query("parties", new String[]{"created_at"},
                "id=?", new String[]{id}, null, null, null)) {
            if (existing.moveToFirst()) {
                values.put("created_at", existing.getLong(0));
                return database.update("parties", values, "id=?", new String[]{id});
            }
        }
        values.put("created_at", now);
        return database.insert("parties", null, values);
    }

    public List<Party> getParties(String storeId, String type) {
        List<Party> result = new ArrayList<>();
        try (Cursor c = getReadableDatabase().query("parties",
                new String[]{"id", "name", "phone", "address", "opening_balance"},
                "store_id=? AND type=?", new String[]{storeId, type},
                null, null, "name COLLATE NOCASE ASC")) {
            while (c.moveToNext()) {
                result.add(new Party(c.getString(0), c.getString(1), c.getString(2),
                        c.getString(3), c.getDouble(4)));
            }
        }
        return result;
    }


    public long saveProduct(String id, String storeId, String name, String barcode,
                            String unit, double purchasePrice, double salePrice,
                            double stock, long now) {
        ContentValues values = new ContentValues();
        values.put("id", id);
        values.put("store_id", storeId);
        values.put("name", name.trim());
        values.put("barcode", barcode);
        values.put("unit", unit);
        values.put("purchase_price", purchasePrice);
        values.put("sale_price", salePrice);
        values.put("stock", stock);
        values.put("updated_at", now);
        values.put("sync_state", "PENDING");
        SQLiteDatabase database = getWritableDatabase();
        try (Cursor existing = database.query("products", new String[]{"created_at"},
                "id=?", new String[]{id}, null, null, null)) {
            if (existing.moveToFirst()) {
                values.put("created_at", existing.getLong(0));
                return database.update("products", values, "id=?", new String[]{id});
            }
        }
        values.put("created_at", now);
        return database.insert("products", null, values);
    }

    public List<Product> getProducts(String storeId) {
        List<Product> result = new ArrayList<>();
        try (Cursor c = getReadableDatabase().query("products",
                new String[]{"id", "name", "barcode", "unit", "purchase_price", "sale_price", "stock"},
                "store_id=?", new String[]{storeId}, null, null, "name COLLATE NOCASE ASC")) {
            while (c.moveToNext()) {
                result.add(new Product(c.getString(0), c.getString(1), c.getString(2),
                        c.getString(3), c.getDouble(4), c.getDouble(5), c.getDouble(6)));
            }
        }
        return result;
    }



    /** Returns [customer receivable, supplier payable] from opening balances and saved trades. */
    public double[] getOutstandingTotals(String storeId) {
        double receivable = 0, payable = 0;
        receivable = getTypeOutstanding(storeId, "CUSTOMER");
        payable = getTypeOutstanding(storeId, "SUPPLIER");
        return new double[]{receivable,payable};
    }


    private double getTypeOutstanding(String storeId, String partyType) {
        String txType = "CUSTOMER".equals(partyType) ? "SALE" : "PURCHASE";
        double opening = 0, trades = 0, payments = 0;
        try (Cursor x = getReadableDatabase().rawQuery(
                "SELECT COALESCE(SUM(opening_balance),0) FROM parties WHERE store_id=? AND type=?",
                new String[]{storeId, partyType})) { if (x.moveToFirst()) opening = x.getDouble(0); }
        try (Cursor x = getReadableDatabase().rawQuery(
                "SELECT COALESCE(SUM(total-paid),0) FROM transactions WHERE store_id=? AND type=?",
                new String[]{storeId, txType})) { if (x.moveToFirst()) trades = x.getDouble(0); }
        try (Cursor x = getReadableDatabase().rawQuery(
                "SELECT COALESCE(SUM(amount),0) FROM party_payments WHERE store_id=? AND party_type=?",
                new String[]{storeId, partyType})) { if (x.moveToFirst()) payments = x.getDouble(0); }
        return opening + trades - payments;
    }

    public double getPartyOutstanding(String storeId, String partyId, String partyType) {
        String txType = "CUSTOMER".equals(partyType) ? "SALE" : "PURCHASE";
        double opening = 0, trades = 0, payments = 0;
        try (Cursor x = getReadableDatabase().rawQuery(
                "SELECT opening_balance FROM parties WHERE id=? AND store_id=? AND type=?",
                new String[]{partyId, storeId, partyType})) { if (x.moveToFirst()) opening = x.getDouble(0); }
        try (Cursor x = getReadableDatabase().rawQuery(
                "SELECT COALESCE(SUM(total-paid),0) FROM transactions WHERE party_id=? AND store_id=? AND type=?",
                new String[]{partyId, storeId, txType})) { if (x.moveToFirst()) trades = x.getDouble(0); }
        try (Cursor x = getReadableDatabase().rawQuery(
                "SELECT COALESCE(SUM(amount),0) FROM party_payments WHERE party_id=? AND store_id=?",
                new String[]{partyId, storeId})) { if (x.moveToFirst()) payments = x.getDouble(0); }
        return opening + trades - payments;
    }

    public long savePartyPayment(String id, String storeId, String partyId, String partyType,
                                 double amount, String note, long now) {
        if (!"CUSTOMER".equals(partyType) && !"SUPPLIER".equals(partyType))
            throw new IllegalArgumentException("অ্যাকাউন্টের ধরন সঠিক নয়");
        if (amount <= 0) throw new IllegalArgumentException("টাকার অঙ্ক শূন্যের বেশি দিন");
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            double outstanding = getPartyOutstanding(storeId, partyId, partyType);
            if (outstanding < -0.000001) throw new IllegalStateException("এই খাতায় আগের হিসাবের গড়মিল আছে");
            if (amount > outstanding + 0.000001)
                throw new IllegalArgumentException("পরিশোধের অঙ্ক বকেয়া টাকার বেশি হতে পারবে না");
            ContentValues values = new ContentValues();
            values.put("id", id); values.put("store_id", storeId); values.put("party_id", partyId);
            values.put("party_type", partyType); values.put("amount", amount); values.put("note", note);
            values.put("occurred_at", now); values.put("created_at", now); values.put("sync_state", "PENDING");
            long result = db.insertOrThrow("party_payments", null, values);
            db.setTransactionSuccessful();
            return result;
        } finally { db.endTransaction(); }
    }

    public List<LedgerTransaction> getRecentTransactions(String storeId, int limit) {
        List<LedgerTransaction> result = new ArrayList<>();
        // Aggregate all item lines so a multi-product invoice appears only once.
        String sql = "SELECT t.type, COALESCE(p.name,'—'), " +
                "COALESCE((SELECT GROUP_CONCAT(i.product_name || ' × ' || i.quantity, ', ') " +
                "FROM transaction_items i WHERE i.transaction_id=t.id),'—'), 1, " +
                "t.total, t.paid, t.occurred_at FROM transactions t " +
                "LEFT JOIN parties p ON p.id=t.party_id " +
                "WHERE t.store_id=? ORDER BY t.occurred_at DESC LIMIT ?";
        try (Cursor c = getReadableDatabase().rawQuery(sql,
                new String[]{storeId, String.valueOf(Math.max(1, limit))})) {
            while (c.moveToNext()) result.add(new LedgerTransaction(c.getString(0), c.getString(1),
                    c.getString(2), c.getDouble(3), c.getDouble(4), c.getDouble(5), c.getLong(6)));
        }
        return result;
    }

    public static final class LedgerTransaction {
        public final String type, partyName, productName;
        public final double quantity, total, paid;
        public final long occurredAt;
        LedgerTransaction(String type, String partyName, String productName,
                          double quantity, double total, double paid, long occurredAt) {
            this.type=type; this.partyName=partyName; this.productName=productName;
            this.quantity=quantity; this.total=total; this.paid=paid; this.occurredAt=occurredAt;
        }
    }

    /** Save one sale/purchase line atomically with its stock movement. */
    public long saveTransaction(String id, String storeId, String partyId, String type,
                                String productId, String productName, double quantity,
                                double unitPrice, double paid, String note, long now) {
        if (!"SALE".equals(type) && !"PURCHASE".equals(type))
            throw new IllegalArgumentException("Invalid transaction type");
        if (quantity <= 0 || unitPrice < 0 || paid < 0)
            throw new IllegalArgumentException("Invalid transaction amount");
        double total = quantity * unitPrice;
        if (paid > total) throw new IllegalArgumentException("Paid amount exceeds total");
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            double stock;
            try (Cursor p = db.query("products", new String[]{"stock"}, "id=? AND store_id=?",
                    new String[]{productId, storeId}, null, null, null)) {
                if (!p.moveToFirst()) throw new IllegalStateException("Product not found");
                stock = p.getDouble(0);
            }
            if ("SALE".equals(type) && stock < quantity)
                throw new IllegalStateException("স্টকে পর্যাপ্ত পণ্য নেই");
            ContentValues tx = new ContentValues();
            tx.put("id", id); tx.put("store_id", storeId); tx.put("party_id", partyId);
            tx.put("type", type); tx.put("total", total); tx.put("paid", paid);
            tx.put("note", note); tx.put("occurred_at", now); tx.put("created_at", now);
            tx.put("sync_state", "PENDING");
            long inserted = db.insertOrThrow("transactions", null, tx);
            ContentValues item = new ContentValues();
            item.put("id", java.util.UUID.randomUUID().toString());
            item.put("transaction_id", id); item.put("product_id", productId);
            item.put("product_name", productName); item.put("quantity", quantity);
            item.put("unit_price", unitPrice); item.put("line_total", total);
            db.insertOrThrow("transaction_items", null, item);
            ContentValues update = new ContentValues();
            update.put("stock", "SALE".equals(type) ? stock - quantity : stock + quantity);
            update.put("updated_at", now); update.put("sync_state", "PENDING");
            db.update("products", update, "id=? AND store_id=?", new String[]{productId, storeId});
            db.setTransactionSuccessful();
            return inserted;
        } finally { db.endTransaction(); }
    }


    /** Save a cashbox entry locally. Types: CASH_SALE, CASH_PURCHASE, EXPENSE. */
    public long saveCashEntry(String id, String storeId, String type, double amount, String note, long now) {
        if (!"CASH_SALE".equals(type) && !"CASH_PURCHASE".equals(type) && !"EXPENSE".equals(type))
            throw new IllegalArgumentException("Invalid cash entry type");
        if (amount <= 0) throw new IllegalArgumentException("টাকার অঙ্ক শূন্যের বেশি হতে হবে");
        ContentValues values = new ContentValues();
        values.put("id", id); values.put("store_id", storeId); values.put("type", type);
        values.put("amount", amount); values.put("note", note);
        values.put("occurred_at", now); values.put("created_at", now); values.put("sync_state", "PENDING");
        return getWritableDatabase().insertOrThrow("cash_entries", null, values);
    }

    /** Returns today's cash sales, cash purchases and expenses in that order. */
    public double[] getTodayCashSummary(String storeId, long dayStart, long dayEnd) {
        double[] sums = new double[3];
        String[] types = new String[]{"CASH_SALE", "CASH_PURCHASE", "EXPENSE"};
        for (int i=0;i<types.length;i++) {
            try (Cursor c = getReadableDatabase().rawQuery(
                    "SELECT COALESCE(SUM(amount),0) FROM cash_entries WHERE store_id=? AND type=? AND occurred_at>=? AND occurred_at<?",
                    new String[]{storeId, types[i], String.valueOf(dayStart), String.valueOf(dayEnd)})) {
                if (c.moveToFirst()) sums[i] = c.getDouble(0);
            }
        }
        return sums;
    }

    public List<CashEntry> getRecentCashEntries(String storeId, int limit) {
        List<CashEntry> result = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT type, amount, note, occurred_at FROM cash_entries WHERE store_id=? ORDER BY occurred_at DESC LIMIT ?",
                new String[]{storeId, String.valueOf(Math.max(1, limit))})) {
            while (c.moveToNext()) result.add(new CashEntry(c.getString(0), c.getDouble(1), c.getString(2), c.getLong(3)));
        }
        return result;
    }


    public long saveMultiTransaction(String id, String storeId, String partyId, String type,
                                     List<TransactionLine> lines, double paid, String note, long now) {
        if (!"SALE".equals(type) && !"PURCHASE".equals(type))
            throw new IllegalArgumentException("Invalid transaction type");
        if (lines == null || lines.isEmpty() || paid < 0)
            throw new IllegalArgumentException("লেনদেনে অন্তত একটি পণ্য দিন");
        double total = 0;
        for (TransactionLine line : lines) {
            if (line.quantity <= 0 || line.unitPrice < 0)
                throw new IllegalArgumentException("পণ্যের পরিমাণ ও দাম সঠিক দিন");
            total += line.quantity * line.unitPrice;
        }
        if (paid > total) throw new IllegalArgumentException("পরিশোধের অঙ্ক মোট টাকার চেয়ে বেশি");
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            java.util.LinkedHashMap<String, Double> stocks = new java.util.LinkedHashMap<>();
            for (TransactionLine line : lines) {
                double current;
                if (stocks.containsKey(line.productId)) current = stocks.get(line.productId);
                else {
                    try (Cursor p = db.query("products", new String[]{"stock"}, "id=? AND store_id=?",
                            new String[]{line.productId, storeId}, null, null, null)) {
                        if (!p.moveToFirst()) throw new IllegalStateException("পণ্য পাওয়া যায়নি");
                        current = p.getDouble(0);
                    }
                }
                double next = "SALE".equals(type) ? current - line.quantity : current + line.quantity;
                if ("SALE".equals(type) && next < -0.000001)
                    throw new IllegalStateException("স্টকে পর্যাপ্ত পণ্য নেই: " + line.productName);
                stocks.put(line.productId, next);
            }
            ContentValues tx = new ContentValues();
            tx.put("id", id); tx.put("store_id", storeId); tx.put("party_id", partyId);
            tx.put("type", type); tx.put("total", total); tx.put("paid", paid);
            tx.put("note", note); tx.put("occurred_at", now); tx.put("created_at", now);
            tx.put("sync_state", "PENDING");
            long inserted = db.insertOrThrow("transactions", null, tx);
            for (TransactionLine line : lines) {
                ContentValues item = new ContentValues();
                item.put("id", java.util.UUID.randomUUID().toString());
                item.put("transaction_id", id); item.put("product_id", line.productId);
                item.put("product_name", line.productName); item.put("quantity", line.quantity);
                item.put("unit_price", line.unitPrice); item.put("line_total", line.quantity * line.unitPrice);
                db.insertOrThrow("transaction_items", null, item);
            }
            for (java.util.Map.Entry<String, Double> entry : stocks.entrySet()) {
                ContentValues update = new ContentValues();
                update.put("stock", entry.getValue()); update.put("updated_at", now); update.put("sync_state", "PENDING");
                db.update("products", update, "id=? AND store_id=?", new String[]{entry.getKey(), storeId});
            }
            db.setTransactionSuccessful();
            return inserted;
        } finally { db.endTransaction(); }
    }

    public static final class TransactionLine {
        public final String productId, productName;
        public final double quantity, unitPrice;
        public TransactionLine(String productId, String productName, double quantity, double unitPrice) {
            this.productId=productId; this.productName=productName; this.quantity=quantity; this.unitPrice=unitPrice;
        }
    }

    public static final class CashEntry {
        public final String type, note;
        public final double amount;
        public final long occurredAt;
        CashEntry(String type, double amount, String note, long occurredAt) {
            this.type=type; this.amount=amount; this.note=note; this.occurredAt=occurredAt;
        }
    }

    public static final class Product {
        public final String id, name, barcode, unit;
        public final double purchasePrice, salePrice, stock;
        Product(String id, String name, String barcode, String unit,
                double purchasePrice, double salePrice, double stock) {
            this.id = id; this.name = name; this.barcode = barcode; this.unit = unit;
            this.purchasePrice = purchasePrice; this.salePrice = salePrice; this.stock = stock;
        }
    }

    public static final class Party {
        public final String id;
        public final String name;
        public final String phone;
        public final String address;
        public final double openingBalance;

        Party(String id, String name, String phone, String address, double openingBalance) {
            this.id = id;
            this.name = name;
            this.phone = phone;
            this.address = address;
            this.openingBalance = openingBalance;
        }
    }


    /**
     * Returns unsynced local records grouped by Firestore collection.
     * Stable document IDs make retries idempotent after an interrupted upload.
     */
    public java.util.Map<String, java.util.List<java.util.Map<String, Object>>>
            getPendingCloudDocuments(String storeId) {
        java.util.Map<String, java.util.List<java.util.Map<String, Object>>> result =
                new java.util.LinkedHashMap<>();
        SQLiteDatabase db = getReadableDatabase();

        java.util.List<java.util.Map<String, Object>> partyDocs = new ArrayList<>();
        try (Cursor c = db.rawQuery(
                "SELECT id,type,name,phone,address,opening_balance,created_at,updated_at " +
                "FROM parties WHERE store_id=? AND sync_state='PENDING'",
                new String[]{storeId})) {
            while (c.moveToNext()) {
                java.util.Map<String, Object> m = new java.util.HashMap<>();
                m.put("id", c.getString(0)); m.put("storeId", storeId); m.put("type", c.getString(1));
                m.put("name", c.getString(2)); m.put("phone", c.getString(3)); m.put("address", c.getString(4));
                m.put("openingBalance", c.getDouble(5)); m.put("createdAt", c.getLong(6));
                m.put("updatedAt", c.getLong(7)); partyDocs.add(m);
            }
        }
        result.put("parties", partyDocs);

        java.util.List<java.util.Map<String, Object>> productDocs = new ArrayList<>();
        try (Cursor c = db.rawQuery(
                "SELECT id,name,barcode,unit,purchase_price,sale_price,stock,created_at,updated_at " +
                "FROM products WHERE store_id=? AND sync_state='PENDING'",
                new String[]{storeId})) {
            while (c.moveToNext()) {
                java.util.Map<String, Object> m = new java.util.HashMap<>();
                m.put("id", c.getString(0)); m.put("storeId", storeId); m.put("name", c.getString(1));
                m.put("barcode", c.getString(2)); m.put("unit", c.getString(3));
                m.put("purchasePrice", c.getDouble(4)); m.put("salePrice", c.getDouble(5));
                m.put("stock", c.getDouble(6)); m.put("createdAt", c.getLong(7));
                m.put("updatedAt", c.getLong(8)); productDocs.add(m);
            }
        }
        result.put("products", productDocs);

        java.util.List<java.util.Map<String, Object>> transactionDocs = new ArrayList<>();
        try (Cursor c = db.rawQuery(
                "SELECT id,party_id,type,total,paid,note,occurred_at,created_at " +
                "FROM transactions WHERE store_id=? AND sync_state='PENDING'",
                new String[]{storeId})) {
            while (c.moveToNext()) {
                String transactionId = c.getString(0);
                java.util.Map<String, Object> m = new java.util.HashMap<>();
                m.put("id", transactionId); m.put("storeId", storeId); m.put("partyId", c.getString(1));
                m.put("type", c.getString(2)); m.put("total", c.getDouble(3)); m.put("paid", c.getDouble(4));
                m.put("note", c.getString(5)); m.put("occurredAt", c.getLong(6)); m.put("createdAt", c.getLong(7));
                java.util.List<java.util.Map<String, Object>> itemDocs = new ArrayList<>();
                try (Cursor item = db.rawQuery(
                        "SELECT id,product_id,product_name,quantity,unit_price,line_total " +
                        "FROM transaction_items WHERE transaction_id=? ORDER BY id",
                        new String[]{transactionId})) {
                    while (item.moveToNext()) {
                        java.util.Map<String, Object> line = new java.util.HashMap<>();
                        line.put("id", item.getString(0)); line.put("productId", item.getString(1));
                        line.put("productName", item.getString(2)); line.put("quantity", item.getDouble(3));
                        line.put("unitPrice", item.getDouble(4)); line.put("lineTotal", item.getDouble(5));
                        itemDocs.add(line);
                    }
                }
                m.put("items", itemDocs); transactionDocs.add(m);
            }
        }
        result.put("transactions", transactionDocs);

        java.util.List<java.util.Map<String, Object>> paymentDocs = new ArrayList<>();
        try (Cursor c = db.rawQuery(
                "SELECT id,party_id,party_type,amount,note,occurred_at,created_at " +
                "FROM party_payments WHERE store_id=? AND sync_state='PENDING'",
                new String[]{storeId})) {
            while (c.moveToNext()) {
                java.util.Map<String, Object> m = new java.util.HashMap<>();
                m.put("id", c.getString(0)); m.put("storeId", storeId); m.put("partyId", c.getString(1));
                m.put("partyType", c.getString(2)); m.put("amount", c.getDouble(3)); m.put("note", c.getString(4));
                m.put("occurredAt", c.getLong(5)); m.put("createdAt", c.getLong(6)); paymentDocs.add(m);
            }
        }
        result.put("partyPayments", paymentDocs);

        java.util.List<java.util.Map<String, Object>> cashDocs = new ArrayList<>();
        try (Cursor c = db.rawQuery(
                "SELECT id,type,amount,note,occurred_at,created_at " +
                "FROM cash_entries WHERE store_id=? AND sync_state='PENDING'",
                new String[]{storeId})) {
            while (c.moveToNext()) {
                java.util.Map<String, Object> m = new java.util.HashMap<>();
                m.put("id", c.getString(0)); m.put("storeId", storeId); m.put("type", c.getString(1));
                m.put("amount", c.getDouble(2)); m.put("note", c.getString(3));
                m.put("occurredAt", c.getLong(4)); m.put("createdAt", c.getLong(5)); cashDocs.add(m);
            }
        }
        result.put("cashEntries", cashDocs);
        return result;
    }

    /** Mark one uploaded document as synced only after Firestore confirms the write. */
    public int markCloudDocumentSynced(String collection, String id) {
        String table;
        switch (collection) {
            case "parties": table = "parties"; break;
            case "products": table = "products"; break;
            case "transactions": table = "transactions"; break;
            case "partyPayments": table = "party_payments"; break;
            case "cashEntries": table = "cash_entries"; break;
            default: throw new IllegalArgumentException("Unknown cloud collection");
        }
        ContentValues values = new ContentValues();
        values.put("sync_state", "SYNCED");
        return getWritableDatabase().update(table, values, "id=?", new String[]{id});
    }


    /**
     * Merge one Firestore document into this phone's offline database.
     * Pending local edits are never overwritten by an incoming cloud copy.
     */
    public boolean applyCloudDocument(String collection, java.util.Map<String, Object> data) {
        if (data == null) return false;
        Object rawId = data.get("id");
        Object rawStore = data.get("storeId");
        if (!(rawId instanceof String) || !(rawStore instanceof String)) return false;
        String id = (String) rawId;
        String storeId = (String) rawStore;
        if (id.trim().isEmpty() || storeId.trim().isEmpty()) return false;

        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            ContentValues values = new ContentValues();
            values.put("sync_state", "SYNCED");
            if ("parties".equals(collection)) {
                long updatedAt = cloudLong(data, "updatedAt");
                try (Cursor c = db.query("parties", new String[]{"sync_state","updated_at"},
                        "id=? AND store_id=?", new String[]{id,storeId}, null,null,null)) {
                    if (c.moveToFirst() && ("PENDING".equals(c.getString(0)) || c.getLong(1) > updatedAt))
                        return false;
                }
                values.put("id", id); values.put("store_id", storeId);
                values.put("type", cloudString(data,"type","CUSTOMER"));
                values.put("name", cloudString(data,"name",""));
                values.put("phone", cloudString(data,"phone",null));
                values.put("address", cloudString(data,"address",null));
                values.put("opening_balance", cloudDouble(data,"openingBalance"));
                values.put("created_at", cloudLong(data,"createdAt"));
                values.put("updated_at", updatedAt);
                db.insertWithOnConflict("parties", null, values, SQLiteDatabase.CONFLICT_REPLACE);
            } else if ("products".equals(collection)) {
                long updatedAt = cloudLong(data, "updatedAt");
                try (Cursor c = db.query("products", new String[]{"sync_state","updated_at"},
                        "id=? AND store_id=?", new String[]{id,storeId}, null,null,null)) {
                    if (c.moveToFirst() && ("PENDING".equals(c.getString(0)) || c.getLong(1) > updatedAt))
                        return false;
                }
                values.put("id", id); values.put("store_id", storeId);
                values.put("name", cloudString(data,"name",""));
                values.put("barcode", cloudString(data,"barcode",null));
                values.put("unit", cloudString(data,"unit","পিস"));
                values.put("purchase_price", cloudDouble(data,"purchasePrice"));
                values.put("sale_price", cloudDouble(data,"salePrice"));
                values.put("stock", cloudDouble(data,"stock"));
                values.put("created_at", cloudLong(data,"createdAt"));
                values.put("updated_at", updatedAt);
                db.insertWithOnConflict("products", null, values, SQLiteDatabase.CONFLICT_REPLACE);
            } else if ("transactions".equals(collection)) {
                try (Cursor c = db.query("transactions", new String[]{"id"},
                        "id=? AND store_id=?", new String[]{id,storeId}, null,null,null)) {
                    if (c.moveToFirst()) return false;
                }
                values.put("id", id); values.put("store_id", storeId);
                values.put("party_id", cloudString(data,"partyId",null));
                values.put("type", cloudString(data,"type","SALE"));
                values.put("total", cloudDouble(data,"total"));
                values.put("paid", cloudDouble(data,"paid"));
                values.put("note", cloudString(data,"note",null));
                values.put("occurred_at", cloudLong(data,"occurredAt"));
                values.put("created_at", cloudLong(data,"createdAt"));
                db.insertOrThrow("transactions", null, values);
                Object rawItems = data.get("items");
                if (rawItems instanceof java.util.List) {
                    for (Object rawItem : (java.util.List<?>) rawItems) {
                        if (!(rawItem instanceof java.util.Map)) continue;
                        java.util.Map<?,?> item = (java.util.Map<?,?>) rawItem;
                        Object itemId = item.get("id");
                        Object productId = item.get("productId");
                        if (!(itemId instanceof String) || !(productId instanceof String)) continue;
                        ContentValues line = new ContentValues();
                        line.put("id", (String)itemId); line.put("transaction_id", id);
                        line.put("product_id", (String)productId);
                        line.put("product_name", cloudString(item,"productName",""));
                        line.put("quantity", cloudDouble(item,"quantity"));
                        line.put("unit_price", cloudDouble(item,"unitPrice"));
                        line.put("line_total", cloudDouble(item,"lineTotal"));
                        db.insertWithOnConflict("transaction_items", null, line, SQLiteDatabase.CONFLICT_IGNORE);
                    }
                }
            } else if ("partyPayments".equals(collection)) {
                try (Cursor c = db.query("party_payments", new String[]{"id"},
                        "id=? AND store_id=?", new String[]{id,storeId}, null,null,null)) {
                    if (c.moveToFirst()) return false;
                }
                values.put("id", id); values.put("store_id", storeId);
                values.put("party_id", cloudString(data,"partyId",""));
                values.put("party_type", cloudString(data,"partyType","CUSTOMER"));
                values.put("amount", cloudDouble(data,"amount"));
                values.put("note", cloudString(data,"note",null));
                values.put("occurred_at", cloudLong(data,"occurredAt"));
                values.put("created_at", cloudLong(data,"createdAt"));
                db.insertOrThrow("party_payments", null, values);
            } else if ("cashEntries".equals(collection)) {
                try (Cursor c = db.query("cash_entries", new String[]{"id"},
                        "id=? AND store_id=?", new String[]{id,storeId}, null,null,null)) {
                    if (c.moveToFirst()) return false;
                }
                values.put("id", id); values.put("store_id", storeId);
                values.put("type", cloudString(data,"type","EXPENSE"));
                values.put("amount", cloudDouble(data,"amount"));
                values.put("note", cloudString(data,"note",null));
                values.put("occurred_at", cloudLong(data,"occurredAt"));
                values.put("created_at", cloudLong(data,"createdAt"));
                db.insertOrThrow("cash_entries", null, values);
            } else {
                return false;
            }
            db.setTransactionSuccessful();
            return true;
        } finally {
            db.endTransaction();
        }
    }

    private static String cloudString(java.util.Map<?,?> data, String key, String fallback) {
        Object value = data.get(key);
        return value == null ? fallback : String.valueOf(value);
    }

    private static double cloudDouble(java.util.Map<?,?> data, String key) {
        Object value = data.get(key);
        return value instanceof Number ? ((Number)value).doubleValue() : 0d;
    }

    private static long cloudLong(java.util.Map<?,?> data, String key) {
        Object value = data.get(key);
        return value instanceof Number ? ((Number)value).longValue() : 0L;
    }

    /** Export all local ledger tables for one store as a UTF-8 CSV backup. */
    public String exportCsv(String storeId) {
        StringBuilder out = new StringBuilder("\uFEFF");
        appendCsvRow(out, "record_type","id","date","name","phone","address","barcode","unit",
                "quantity","purchase_price","sale_price","stock","total","paid","balance","note");
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT id,type,name,phone,address,opening_balance,created_at FROM parties WHERE store_id=? ORDER BY type,name", new String[]{storeId})) {
            while (c.moveToNext()) {
                appendCsvRow(out, c.getString(1), c.getString(0), dateCsv(c.getLong(6)),
                        c.getString(2), c.getString(3), c.getString(4), "", "", "", "", "", "",
                        "", "", String.valueOf(c.getDouble(5)), "প্রারম্ভিক ব্যালেন্স");
            }
        }
        try (Cursor c = db.rawQuery("SELECT id,name,barcode,unit,purchase_price,sale_price,stock,updated_at FROM products WHERE store_id=? ORDER BY name", new String[]{storeId})) {
            while (c.moveToNext()) {
                appendCsvRow(out, "PRODUCT", c.getString(0), dateCsv(c.getLong(7)), c.getString(1),
                        "", "", c.getString(2), c.getString(3), "", String.valueOf(c.getDouble(4)),
                        String.valueOf(c.getDouble(5)), String.valueOf(c.getDouble(6)), "", "", "", "");
            }
        }
        try (Cursor c = db.rawQuery("SELECT t.id,t.type,t.occurred_at,COALESCE(p.name,''),t.total,t.paid,t.note FROM transactions t LEFT JOIN parties p ON p.id=t.party_id WHERE t.store_id=? ORDER BY t.occurred_at", new String[]{storeId})) {
            while (c.moveToNext()) {
                appendCsvRow(out, c.getString(1), c.getString(0), dateCsv(c.getLong(2)), c.getString(3),
                        "", "", "", "", "", "", "", "", String.valueOf(c.getDouble(4)),
                        String.valueOf(c.getDouble(5)), String.valueOf(c.getDouble(4)-c.getDouble(5)), c.getString(6));
            }
        }
        // Preserve each purchased/sold product line in the backup, not only transaction totals.
        try (Cursor c = db.rawQuery("SELECT i.id,t.type,t.occurred_at,i.product_name,i.quantity,i.unit_price,i.line_total,t.id,i.product_id FROM transaction_items i INNER JOIN transactions t ON t.id=i.transaction_id WHERE t.store_id=? ORDER BY t.occurred_at,i.id", new String[]{storeId})) {
            while (c.moveToNext()) {
                String itemType = "SALE".equals(c.getString(1)) ? "SALE_ITEM" : "PURCHASE_ITEM";
                appendCsvRow(out, itemType, c.getString(0), dateCsv(c.getLong(2)), c.getString(3),
                        "", "", "", "", String.valueOf(c.getDouble(4)), "", String.valueOf(c.getDouble(5)),
                        "", String.valueOf(c.getDouble(6)), "", "", "transaction_id=" + c.getString(7) + "; product_id=" + c.getString(8));
            }
        }
        try (Cursor c = db.rawQuery("SELECT id,party_type,occurred_at,party_id,amount,note FROM party_payments WHERE store_id=? ORDER BY occurred_at", new String[]{storeId})) {
            while (c.moveToNext()) {
                String partyName = "";
                try (Cursor p = db.query("parties", new String[]{"name"}, "id=?",
                        new String[]{c.getString(3)}, null, null, null)) {
                    if (p.moveToFirst()) partyName = p.getString(0);
                }
                appendCsvRow(out, "CUSTOMER".equals(c.getString(1)) ? "CUSTOMER_RECEIPT" : "SUPPLIER_PAYMENT",
                        c.getString(0), dateCsv(c.getLong(2)), partyName, "", "", "", "", "", "", "", "",
                        "", String.valueOf(c.getDouble(4)), "", c.getString(5));
            }
        }
        try (Cursor c = db.rawQuery("SELECT id,type,occurred_at,amount,note FROM cash_entries WHERE store_id=? ORDER BY occurred_at", new String[]{storeId})) {
            while (c.moveToNext()) {
                appendCsvRow(out, c.getString(1), c.getString(0), dateCsv(c.getLong(2)),
                        "", "", "", "", "", "", "", "", "", String.valueOf(c.getDouble(3)), "", "", c.getString(4));
            }
        }
        return out.toString();
    }

    private static void appendCsvRow(StringBuilder out, String... values) {
        for (int i = 0; i < values.length; i++) {
            if (i > 0) out.append(',');
            out.append(csv(values[i]));
        }
        out.append("\r\n");
    }

    private static String dateCsv(long millis) {
        return new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US)
                .format(new java.util.Date(millis));
    }

    private static String csv(String value) {
        if (value == null) return "";
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

}
