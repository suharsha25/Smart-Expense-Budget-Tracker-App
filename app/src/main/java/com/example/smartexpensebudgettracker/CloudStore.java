package com.example.smartexpensebudgettracker;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.*;

import java.util.*;
import java.util.concurrent.TimeUnit;
import java.nio.charset.StandardCharsets;

final class CloudStore {

    private final FirebaseFirestore db =
            FirebaseFirestore.getInstance();

    private final List<Entry> entries =
            new ArrayList<>();

    private final List<String> categories =
            new ArrayList<>();

    private final Map<String, Long> budgets =
            new HashMap<>();

    private String loadedUser;

    private static boolean configured = false;

    CloudStore() {

        synchronized (CloudStore.class) {

            if (configured) return;

            db.setFirestoreSettings(
                    new FirebaseFirestoreSettings.Builder()
                            .setLocalCacheSettings(
                                    MemoryCacheSettings
                                            .newBuilder()
                                            .build()
                            )
                            .build()
            );

            configured = true;
        }
    }

    private CollectionReference col(
            String uid, String name) {

        return db.collection("users")
                .document(uid)
                .collection(name);
    }

    private static <T> T waitFor(Task<T> task)
            throws Exception {

        return Tasks.await(
                task, 25, TimeUnit.SECONDS);
    }

    void clear() {

        loadedUser = null;

        entries.clear();

        categories.clear();

        budgets.clear();
    }

    private void check(String uid) {

        if (!Objects.equals(loadedUser, uid)
                || uid == null) {

            throw new IllegalStateException(
                    "Data not loaded");
        }
    }

    // Load user data from Firebase

    void load(String uid) throws Exception {

        List<Entry> nextEntries =
                new ArrayList<>();

        List<String> nextCategories =
                new ArrayList<>(Arrays.asList(
                        "Food",
                        "Travel",
                        "Bills",
                        "Studies",
                        "Entertainment",
                        "Other"
                ));

        Map<String, Long> nextBudgets =
                new HashMap<>();

        for (DocumentSnapshot d :
                waitFor(col(uid, "transactions")
                        .get(Source.SERVER))) {

            Long cents = d.getLong("cents");

            String type = d.getString("type");

            String category =
                    d.getString("category");

            String day = d.getString("day");

            String note = d.getString("note");

            if (cents != null
                    && type != null
                    && category != null
                    && day != null
                    && note != null) {

                nextEntries.add(new Entry(
                        d.getId(),
                        type,
                        cents,
                        category,
                        day,
                        note
                ));
            }
        }

        for (DocumentSnapshot d :
                waitFor(col(uid, "categories")
                        .get(Source.SERVER))) {

            String name = d.getString("name");

            if (name != null
                    && nextCategories.stream()
                    .noneMatch(n ->
                            n.equalsIgnoreCase(name))) {

                nextCategories.add(name);
            }
        }

        for (DocumentSnapshot d :
                waitFor(col(uid, "budgets")
                        .get(Source.SERVER))) {

            Long cents = d.getLong("cents");

            if (cents != null) {

                nextBudgets.put(
                        d.getId(), cents);
            }
        }

        entries.clear();

        entries.addAll(nextEntries);

        categories.clear();

        categories.addAll(nextCategories);

        budgets.clear();

        budgets.putAll(nextBudgets);

        loadedUser = uid;
    }

    // Get categories

    List<String> categories(String uid) {

        check(uid);

        List<String> out =
                new ArrayList<>(categories);

        out.sort(String.CASE_INSENSITIVE_ORDER);

        return out;
    }

    // Add a new category

    void addCategory(
            String uid,
            String name) throws Exception {

        check(uid);

        String id = android.util.Base64.encodeToString(
                name.toLowerCase(Locale.ROOT)
                        .getBytes(StandardCharsets.UTF_8),

                android.util.Base64.URL_SAFE
                        | android.util.Base64.NO_WRAP
                        | android.util.Base64.NO_PADDING
        );

        waitFor(col(uid, "categories")
                .document(id)
                .set(Collections.singletonMap(
                        "name", name)));

        categories.add(name);
    }

    // Add income or expense

    void addEntry(
            String uid,
            String type,
            long cents,
            String category,
            String day,
            String note) throws Exception {

        check(uid);

        DocumentReference ref =
                col(uid, "transactions")
                        .document();

        Map<String, Object> data =
                new HashMap<>();

        data.put("type", type);

        data.put("cents", cents);

        data.put("category", category);

        data.put("day", day);

        data.put("note", note);

        waitFor(ref.set(data));

        entries.add(new Entry(
                ref.getId(),
                type,
                cents,
                category,
                day,
                note
        ));
    }

    // Delete a transaction

    void deleteEntry(
            String uid,
            String id) throws Exception {

        check(uid);

        waitFor(col(uid, "transactions")
                .document(id)
                .delete());

        entries.removeIf(e ->
                e.id.equals(id));
    }

    // Set monthly budget

    void setBudget(
            String uid,
            String month,
            long cents) throws Exception {

        check(uid);

        waitFor(col(uid, "budgets")
                .document(month)
                .set(Collections.singletonMap(
                        "cents", cents)));

        budgets.put(month, cents);
    }

    // Get monthly budget

    long budget(String uid, String month) {

        check(uid);

        return budgets.getOrDefault(
                month, 0L);
    }

    // Calculate total income or expenses

    long total(
            String uid,
            String type,
            String prefix) {

        check(uid);

        long total = 0;

        for (Entry e : entries) {

            if (e.type.equals(type)
                    && e.day.startsWith(prefix)) {

                total += e.cents;
            }
        }

        return total;
    }

    // Calculate category-wise expenses

    Map<String, Long> breakdown(
            String uid,
            String month) {

        check(uid);

        Map<String, Long> sums =
                new HashMap<>();

        for (Entry e : entries) {

            if (e.type.equals("Expense")
                    && e.day.startsWith(month)) {

                sums.merge(
                        e.category,
                        e.cents,
                        Long::sum
                );
            }
        }

        Map<String, Long> out =
                new LinkedHashMap<>();

        sums.entrySet()
                .stream()
                .sorted(Map.Entry
                        .<String, Long>comparingByValue()
                        .reversed())
                .forEach(e -> out.put(
                        e.getKey(),
                        e.getValue()
                ));

        return out;
    }

    // Get transaction history

    List<Entry> entries(String uid) {

        check(uid);

        List<Entry> out =
                new ArrayList<>(entries);

        out.sort(Comparator
                .comparing((Entry e) -> e.day)
                .reversed()
                .thenComparing(e -> e.id));

        return out;
    }

    // Transaction data model

    static final class Entry {

        final String id;

        final String type;

        final String category;

        final String day;

        final String note;

        final long cents;

        Entry(
                String id,
                String type,
                long cents,
                String category,
                String day,
                String note) {

            this.id = id;

            this.type = type;

            this.cents = cents;

            this.category = category;

            this.day = day;

            this.note = note;
        }
    }
}