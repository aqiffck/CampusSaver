package campussaver.service;

import campussaver.model.AdminUser;
import campussaver.model.BudgetPlan;
import campussaver.model.ExpenseTransaction;
import campussaver.model.SavingsGoal;
import campussaver.model.SavingsTransaction;
import campussaver.model.SponsorUser;
import campussaver.model.StudentUser;
import campussaver.model.Transaction;
import campussaver.model.User;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;

public class FileService {

    private static final String DATA_FOLDER = "data";
    private static final String USERS_FILE = "data/users.txt";
    private static final String TRANSACTIONS_FILE = "data/transactions.txt";
    private static final String BUDGETS_FILE = "data/budgets.txt";
    private static final String GOALS_FILE = "data/goals.txt";
    private static final String TEMPLATES_FILE = "data/templates.txt";

    public void ensureDataFolder() {
        File folder = new File(DATA_FOLDER);

        if (!folder.exists() && !folder.mkdirs()) {
            System.err.println("Unable to create data folder.");
        }
    }

    private String clean(String text) {
        if (text == null) {
            return "";
        }

        return text.replace("|", "/")
                .replace("\n", " ")
                .replace("\r", " ").trim();
    }

    private void writeFile(String fileName, String[] records, int count) {
        ensureDataFolder();

        try (BufferedWriter writer = new BufferedWriter(new FileWriter(fileName))) {
            for (int i = 0; i < count; i++) {
                if (records[i] != null && !records[i].isBlank()) {
                    writer.write(records[i]);
                    writer.newLine();
                }
            }
        } catch (IOException exception) {
            System.err.println("Unable to save " + fileName
                    + ": " + exception.getMessage());
        }
    }

    // ==================== USERS ====================

    public void saveUsers(User[] users, int count) {
        if (users == null || count < 0 || count > users.length) {
            System.err.println("Invalid user data.");
            return;
        }

        String[] records = new String[count];
        int saved = 0;

        for (int i = 0; i < count; i++) {
            User user = users[i];

            if (user == null) {
                continue;
            }

            String id = clean(user.getUserId());
            String name = clean(user.getName());
            String currency = clean(user.getBaseCurrency());

            if (user.getUserRole().equals("STUDENT")) {
                StudentUser student = (StudentUser) user;

                records[saved++] = id + "|STUDENT|" + name + "|"
                        + currency + "|"
                        + clean(student.getLivingType()) + "|"
                        + student.hasScholarship() + "|"
                        + student.getMonthlyBudgetCents() + "|"
                        + clean(student.getSponsorId());

            } else if (user.getUserRole().equals("ADMIN")) {
                AdminUser admin = (AdminUser) user;

                records[saved++] = id + "|ADMIN|" + name + "|"
                        + currency + "|"
                        + clean(admin.getDepartment()) + "|false|0|";

            } else if (user.getUserRole().equals("SPONSOR")) {
                records[saved++] = id + "|SPONSOR|" + name + "|"
                        + currency + "||false|0|";
            }
        }

        writeFile(USERS_FILE, records, saved);
    }

    public int loadUsers(User[] users) {
        if (users == null) {
            return 0;
        }

        File file = new File(USERS_FILE);

        if (!file.exists()) {
            return 0;
        }

        int count = 0;

        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;

            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }

                String[] fields = line.split("\\|", -1);

                try {
                    if (fields.length != 8 || count >= users.length) {
                        continue;
                    }

                    String id = fields[0];
                    String role = fields[1];
                    String name = fields[2];
                    String currency = fields[3];

                    if (role.equals("STUDENT")) {
                        if (!fields[5].equalsIgnoreCase("true")
                                && !fields[5].equalsIgnoreCase("false")) {
                            continue;
                        }

                        StudentUser student = new StudentUser(
                                id,
                                name,
                                currency,
                                fields[4],
                                Boolean.parseBoolean(fields[5]),
                                Long.parseLong(fields[6])
                        );

                        student.setSponsorId(fields[7]);
                        users[count++] = student;

                    } else if (role.equals("ADMIN")) {
                        users[count++] = new AdminUser(
                                id, name, currency, fields[4]);

                    } else if (role.equals("SPONSOR")) {
                        users[count++] = new SponsorUser(
                                id, name, currency);
                    }

                } catch (IllegalArgumentException exception) {
                    System.err.println("Skipping invalid user record: " + line);
                }
            }

        } catch (IOException exception) {
            System.err.println("Unable to load users: "
                    + exception.getMessage());
        }

        return count;
    }

    // ==================== TRANSACTIONS ====================

    public void saveTransactions(Transaction[] transactions, int count) {
        if (transactions == null || count < 0
                || count > transactions.length) {
            System.err.println("Invalid transaction data.");
            return;
        }

        String[] records = new String[count];
        int saved = 0;

        for (int i = 0; i < count; i++) {
            if (transactions[i] != null) {
                records[saved++] = clean(transactions[i].toFileFormat());
            }
        }

        writeFile(TRANSACTIONS_FILE, records, saved);
    }

    public int loadTransactions(Transaction[] transactions) {
        if (transactions == null) {
            return 0;
        }

        File file = new File(TRANSACTIONS_FILE);

        if (!file.exists()) {
            return 0;
        }

        int count = 0;

        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;

            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }

                String[] fields = line.split("\\|", -1);

                try {
                    if (fields.length != 9 || count >= transactions.length) {
                        continue;
                    }

                    String id = fields[0];
                    String type = fields[1];
                    String userId = fields[2];
                    long cents = Long.parseLong(fields[3]);
                    String date = fields[4];
                    String description = fields[5];

                    if (type.equals("EXPENSE")) {
                        if (!fields[7].equalsIgnoreCase("true")
                                && !fields[7].equalsIgnoreCase("false")) {
                            continue;
                        }

                        transactions[count++] = new ExpenseTransaction(
                                id,
                                userId,
                                cents,
                                date,
                                description,
                                fields[6],
                                Boolean.parseBoolean(fields[7])
                        );

                    } else if (type.equals("SAVINGS")) {
                        transactions[count++] = new SavingsTransaction(
                                id,
                                userId,
                                cents,
                                date,
                                description,
                                fields[6],
                                fields[8]
                        );
                    }

                } catch (IllegalArgumentException exception) {
                    System.err.println("Skipping invalid transaction: " + line);
                }
            }

        } catch (IOException exception) {
            System.err.println("Unable to load transactions: "
                    + exception.getMessage());
        }

        return count;
    }

    // ==================== SAVINGS GOALS ====================

    public void saveGoals(SavingsGoal[] goals, int count) {
        if (goals == null || count < 0 || count > goals.length) {
            System.err.println("Invalid goal data.");
            return;
        }

        String[] records = new String[count];
        int saved = 0;

        for (int i = 0; i < count; i++) {
            if (goals[i] != null) {
                records[saved++] = clean(goals[i].toFileFormat());
            }
        }

        writeFile(GOALS_FILE, records, saved);
    }

    public int loadGoals(SavingsGoal[] goals) {
        if (goals == null) {
            return 0;
        }

        File file = new File(GOALS_FILE);

        if (!file.exists()) {
            return 0;
        }

        int count = 0;

        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;

            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }

                String[] fields = line.split("\\|", -1);

                try {
                    if (fields.length != 5 || count >= goals.length) {
                        continue;
                    }

                    goals[count++] = new SavingsGoal(
                            fields[0],
                            fields[1],
                            fields[2],
                            Long.parseLong(fields[3]),
                            Long.parseLong(fields[4])
                    );

                } catch (IllegalArgumentException exception) {
                    System.err.println("Skipping invalid goal: " + line);
                }
            }

        } catch (IOException exception) {
            System.err.println("Unable to load goals: "
                    + exception.getMessage());
        }

        return count;
    }

    // ==================== BUDGETS ====================

    public void saveBudgets(String[] userIds, BudgetPlan[] plans, int count) {
        if (userIds == null || plans == null || count < 0
                || count > userIds.length || count > plans.length) {
            System.err.println("Invalid budget data.");
            return;
        }

        String[] records = new String[count * BudgetPlan.MAX];
        int saved = 0;

        for (int i = 0; i < count; i++) {
            if (plans[i] == null || userIds[i] == null) {
                continue;
            }

            for (int j = 0; j < plans[i].getCount(); j++) {
                records[saved++] = clean(userIds[i]) + "|"
                        + clean(plans[i].getCategory(j)) + "|"
                        + plans[i].getPercent(j);
            }
        }

        writeFile(BUDGETS_FILE, records, saved);
    }

    public int loadBudgets(String[] userIds, BudgetPlan[] plans) {
        if (userIds == null || plans == null) {
            return 0;
        }

        File file = new File(BUDGETS_FILE);

        if (!file.exists()) {
            return 0;
        }

        int count = 0;

        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;

            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }

                String[] fields = line.split("\\|", -1);

                try {
                    if (fields.length != 3) {
                        continue;
                    }

                    int percent = Integer.parseInt(fields[2]);

                    if (percent < 0 || percent > 100) {
                        continue;
                    }

                    int index = -1;

                    for (int i = 0; i < count; i++) {
                        if (userIds[i].equals(fields[0])) {
                            index = i;
                            break;
                        }
                    }

                    if (index == -1) {
                        if (count >= userIds.length || count >= plans.length) {
                            continue;
                        }

                        index = count++;
                        userIds[index] = fields[0];
                        plans[index] = new BudgetPlan();
                    }

                    if (!plans[index].add(fields[1], percent)) {
                        System.err.println(
                                "Skipping invalid or excess budget category: " + line);
                    }

                } catch (IllegalArgumentException exception) {
                    System.err.println("Skipping invalid budget: " + line);
                }
            }

        } catch (IOException exception) {
            System.err.println("Unable to load budgets: "
                    + exception.getMessage());
        }

        return count;
    }

    // ==================== TEMPLATES ====================

    public void saveTemplates(BudgetPlan hostel, BudgetPlan commuter) {
        String[] records = new String[20];
        int saved = 0;

        if (hostel != null) {
            for (int i = 0; i < hostel.getCount(); i++) {
                records[saved++] = "HOSTEL|"
                        + clean(hostel.getCategory(i)) + "|"
                        + hostel.getPercent(i);
            }
        }

        if (commuter != null) {
            for (int i = 0; i < commuter.getCount(); i++) {
                records[saved++] = "COMMUTER|"
                        + clean(commuter.getCategory(i)) + "|"
                        + commuter.getPercent(i);
            }
        }

        writeFile(TEMPLATES_FILE, records, saved);
    }

    public int loadTemplates(BudgetPlan hostel, BudgetPlan commuter) {
        if (hostel == null || commuter == null) {
            return 0;
        }

        if (hostel.getCount() > 0 || commuter.getCount() > 0) {
            return 0;
        }

        File file = new File(TEMPLATES_FILE);

        if (!file.exists()) {
            createDefaultTemplates(hostel, commuter);
            saveTemplates(hostel, commuter);
            return 0;
        }

        BudgetPlan loadedHostel = new BudgetPlan();
        BudgetPlan loadedCommuter = new BudgetPlan();

        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;

            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }

                String[] fields = line.split("\\|", -1);

                try {
                    if (fields.length != 3) {
                        System.err.println("Skipping invalid template: " + line);
                        continue;
                    }

                    int percent = Integer.parseInt(fields[2]);
                    BudgetPlan target;

                    if (fields[0].equals("HOSTEL")) {
                        target = loadedHostel;
                    } else if (fields[0].equals("COMMUTER")) {
                        target = loadedCommuter;
                    } else {
                        System.err.println(
                                "Skipping template with unknown living type: " + line);
                        continue;
                    }

                    if (!target.add(fields[1], percent)) {
                        System.err.println(
                                "Skipping invalid or excess template category: " + line);
                    }

                } catch (IllegalArgumentException exception) {
                    System.err.println("Skipping invalid template: " + line);
                }
            }

        } catch (IOException exception) {
            System.err.println("Unable to load templates: "
                    + exception.getMessage());
            return 0;
        }

        int hostelTotal = 0;
        int commuterTotal = 0;

        for (int i = 0; i < loadedHostel.getCount(); i++) {
            hostelTotal += loadedHostel.getPercent(i);
        }

        for (int i = 0; i < loadedCommuter.getCount(); i++) {
            commuterTotal += loadedCommuter.getPercent(i);
        }

        if (hostelTotal != 100 || commuterTotal != 100) {
            createDefaultTemplates(hostel, commuter);
            saveTemplates(hostel, commuter);
            return 0;
        }

        int loaded = 0;

        for (int i = 0; i < loadedHostel.getCount(); i++) {
            if (hostel.add(
                    loadedHostel.getCategory(i),
                    loadedHostel.getPercent(i))) {
                loaded++;
            }
        }

        for (int i = 0; i < loadedCommuter.getCount(); i++) {
            if (commuter.add(
                    loadedCommuter.getCategory(i),
                    loadedCommuter.getPercent(i))) {
                loaded++;
            }
        }

        return loaded;
    }

    private void createDefaultTemplates(BudgetPlan hostel, BudgetPlan commuter) {
        hostel.add("Food", 40);
        hostel.add("Transport", 10);
        hostel.add("Education", 20);
        hostel.add("Personal", 20);
        hostel.add("Emergency", 10);

        commuter.add("Food", 35);
        commuter.add("Transport", 25);
        commuter.add("Education", 15);
        commuter.add("Personal", 15);
        commuter.add("Emergency", 10);
    }

    // ==================== REPORTS ====================

    public void saveReport(String fileName, String content) {
        if (fileName == null || fileName.isBlank() || content == null) {
            System.err.println("Invalid report data.");
            return;
        }

        ensureDataFolder();

        File file = new File(DATA_FOLDER, fileName);

        try (BufferedWriter writer = new BufferedWriter(new FileWriter(file))) {
            writer.write(content);

        } catch (IOException exception) {
            System.err.println("Unable to save report: "
                    + exception.getMessage());
        }
    }
}