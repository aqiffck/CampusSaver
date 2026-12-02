package campussaver.service;

import campussaver.model.AdminUser;
import campussaver.model.BudgetPlan;
import campussaver.model.SponsorUser;
import campussaver.model.StudentUser;
import campussaver.model.User;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public class FileService {

    private static final String BUDGETS_FILE = "data/budgets.txt";
    private static final String TEMPLATES_FILE = "data/templates.txt";

    // =========================================================
    // DIRECTORY MANAGEMENT
    // =========================================================

    public void ensureDataFolder() {
        try {
            Files.createDirectories(Paths.get("data"));
        } catch (IOException | SecurityException exception) {
            System.err.println("Unable to create data folder: "
                    + exception.getMessage());
        }
    }

    // =========================================================
    // GENERIC FILE STORAGE
    // =========================================================

    /**
     * Saves plain text records to a specified file.
     * Existing contents are replaced.
     */
    public boolean saveRecords(String filePath, String[] records) {
        if (filePath == null || filePath.isBlank() || records == null) {
            return false;
        }

        Path path = Paths.get(filePath);

        try {
            Path parent = path.getParent();

            if (parent != null) {
                Files.createDirectories(parent);
            }

            try (BufferedWriter writer = Files.newBufferedWriter(
                    path, StandardCharsets.UTF_8)) {

                for (String record : records) {
                    if (record != null && !record.isBlank()) {
                        writer.write(record);
                        writer.newLine();
                    }
                }
            }

            return true;

        } catch (IOException | SecurityException exception) {
            System.err.println("Unable to save data: "
                    + exception.getMessage());
            return false;
        }
    }

    /**
     * Loads plain text records from a specified file.
     * Returns an empty array if the file does not exist.
     */
    public String[] loadRecords(String filePath) {
        if (filePath == null || filePath.isBlank()) {
            return new String[0];
        }

        Path path = Paths.get(filePath);

        if (!Files.isRegularFile(path)) {
            return new String[0];
        }

        int count = 0;

        try (BufferedReader reader = Files.newBufferedReader(
                path, StandardCharsets.UTF_8)) {

            String line;

            while ((line = reader.readLine()) != null) {
                if (!line.isBlank()) {
                    count++;
                }
            }

        } catch (IOException | SecurityException exception) {
            System.err.println("Unable to read data: "
                    + exception.getMessage());
            return new String[0];
        }

        String[] records = new String[count];
        int index = 0;

        try (BufferedReader reader = Files.newBufferedReader(
                path, StandardCharsets.UTF_8)) {

            String line;

            while ((line = reader.readLine()) != null) {
                if (!line.isBlank() && index < records.length) {
                    records[index++] = line;
                }
            }

        } catch (IOException | SecurityException exception) {
            System.err.println("Unable to finish reading data: "
                    + exception.getMessage());
            return new String[0];
        }

        return records;
    }

    // =========================================================
    // TEXT FIELD SANITIZATION
    // =========================================================

    /**
     * Cleans an individual text field before serialization.
     * Never apply this to an entire pipe-delimited record.
     */
    private String clean(String text) {
        if (text == null) {
            return "";
        }

        return text.replace("|", "/")
                .replace("\n", " ")
                .replace("\r", " ")
                .trim();
    }

    // =========================================================
    // USER STORAGE
    // =========================================================

    /**
     * Converts an individual user into its file format.
     */
    private String serializeUser(User user) {
        if (user == null) {
            return null;
        }

        if (user instanceof StudentUser) {
            StudentUser student = (StudentUser) user;

            return clean(student.getUserId()) + "|STUDENT|"
                    + clean(student.getName()) + "|"
                    + clean(student.getBaseCurrency()) + "|"
                    + clean(student.getLivingType()) + "|"
                    + student.hasScholarship() + "|"
                    + student.getMonthlyBudgetCents() + "|"
                    + clean(student.getSponsorId());
        }

        if (user instanceof AdminUser) {
            AdminUser admin = (AdminUser) user;

            return clean(admin.getUserId()) + "|ADMIN|"
                    + clean(admin.getName()) + "|"
                    + clean(admin.getBaseCurrency()) + "|"
                    + clean(admin.getDepartment());
        }

        if (user instanceof SponsorUser) {
            SponsorUser sponsor = (SponsorUser) user;

            return clean(sponsor.getUserId()) + "|SPONSOR|"
                    + clean(sponsor.getName()) + "|"
                    + clean(sponsor.getBaseCurrency());
        }

        return null;
    }

    /**
     * Saves actual user objects.
     */
    public boolean saveUsers(String filePath, User[] users) {
        if (filePath == null || filePath.isBlank() || users == null) {
            return false;
        }

        String[] records = new String[users.length];
        int count = 0;

        for (int i = 0; i < users.length; i++) {
            String record = serializeUser(users[i]);

            if (record != null) {
                records[count++] = record;
            }
        }

        String[] validRecords = new String[count];

        for (int i = 0; i < count; i++) {
            validRecords[i] = records[i];
        }

        return saveRecords(filePath, validRecords);
    }

    /**
     * Loads actual user objects.
     */
    public User[] loadUsers(String filePath) {
        String[] records = loadRecords(filePath);
        User[] loadedUsers = new User[records.length];
        int count = 0;

        for (String record : records) {
            String[] fields = record.split("\\|", -1);

            try {
                if (fields.length == 5 && "ADMIN".equals(fields[1])) {

                    loadedUsers[count++] = new AdminUser(
                            fields[0],
                            fields[2],
                            fields[3],
                            fields[4]
                    );

                } else if (fields.length == 8
                        && "STUDENT".equals(fields[1])) {

                    if (!"true".equalsIgnoreCase(fields[5])
                            && !"false".equalsIgnoreCase(fields[5])) {
                        throw new IllegalArgumentException(
                                "Invalid scholarship value");
                    }

                    StudentUser student = new StudentUser(
                            fields[0],
                            fields[2],
                            fields[3],
                            fields[4],
                            Boolean.parseBoolean(fields[5]),
                            Long.parseLong(fields[6])
                    );

                    student.setSponsorId(fields[7]);
                    loadedUsers[count++] = student;

                } else if (fields.length == 4
                        && "SPONSOR".equals(fields[1])) {

                    loadedUsers[count++] = new SponsorUser(
                            fields[0],
                            fields[2],
                            fields[3]
                    );
                }

            } catch (IllegalArgumentException exception) {
                System.err.println("Skipping malformed user record: "
                        + record);
            }
        }

        User[] result = new User[count];

        for (int i = 0; i < count; i++) {
            result[i] = loadedUsers[i];
        }

        return result;
    }

    // =========================================================
    // BUDGET STORAGE
    // =========================================================

    public boolean saveBudgets(
            String[] userIds,
            BudgetPlan[] plans,
            int count) {

        if (userIds == null || plans == null || count < 0
                || count > userIds.length || count > plans.length) {
            return false;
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

        return saveRecords(BUDGETS_FILE, records);
    }

    public int loadBudgets(String[] userIds, BudgetPlan[] plans) {
        if (userIds == null || plans == null) {
            return 0;
        }

        String[] lines = loadRecords(BUDGETS_FILE);
        int count = 0;

        for (String line : lines) {
            String[] fields = line.split("\\|", -1);

            try {
                if (fields.length != 3) {
                    System.err.println("Skipping invalid budget: " + line);
                    continue;
                }

                int percent = Integer.parseInt(fields[2].trim());

                if (percent < 0 || percent > 100) {
                    System.err.println("Skipping invalid budget: " + line);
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
                            "Skipping invalid or excess category: " + line);
                }

            } catch (IllegalArgumentException exception) {
                System.err.println("Skipping invalid budget: " + line);
            }
        }

        return count;
    }

    // =========================================================
    // BUDGET TEMPLATE STORAGE
    // =========================================================

    public boolean saveTemplates(BudgetPlan hostel, BudgetPlan commuter) {
        String[] records = new String[BudgetPlan.MAX * 2];
        int saved = 0;

        if (hostel != null) {
            for (int i = 0; i < hostel.getCount(); i++) {
                records[saved++] = "HOSTEL|"
                        + clean(hostel.getCategory(i))
                        + "|" + hostel.getPercent(i);
            }
        }

        if (commuter != null) {
            for (int i = 0; i < commuter.getCount(); i++) {
                records[saved++] = "COMMUTER|"
                        + clean(commuter.getCategory(i))
                        + "|" + commuter.getPercent(i);
            }
        }

        return saveRecords(TEMPLATES_FILE, records);
    }

    public int loadTemplates(BudgetPlan hostel, BudgetPlan commuter) {
        if (hostel == null || commuter == null) {
            return 0;
        }

        if (hostel.getCount() > 0 || commuter.getCount() > 0) {
            return 0;
        }

        BudgetPlan h = new BudgetPlan();
        BudgetPlan c = new BudgetPlan();

        for (String line : loadRecords(TEMPLATES_FILE)) {
            String[] fields = line.split("\\|", -1);

            try {
                if (fields.length != 3) {
                    System.err.println(
                            "Skipping invalid template: " + line);
                    continue;
                }

                int percent = Integer.parseInt(fields[2].trim());
                BudgetPlan target;

                if (fields[0].equals("HOSTEL")) {
                    target = h;
                } else if (fields[0].equals("COMMUTER")) {
                    target = c;
                } else {
                    System.err.println(
                            "Skipping unknown living type: " + line);
                    continue;
                }

                if (!target.add(fields[1], percent)) {
                    System.err.println(
                            "Skipping invalid or excess category: " + line);
                }

            } catch (IllegalArgumentException exception) {
                System.err.println("Skipping invalid template: " + line);
            }
        }

        if (totalPercent(h) != 100 || totalPercent(c) != 100) {
            createDefaultTemplates(hostel, commuter);
            saveTemplates(hostel, commuter);
            return 0;
        }

        int loaded = 0;

        for (int i = 0; i < h.getCount(); i++) {
            if (hostel.add(h.getCategory(i), h.getPercent(i))) {
                loaded++;
            }
        }

        for (int i = 0; i < c.getCount(); i++) {
            if (commuter.add(c.getCategory(i), c.getPercent(i))) {
                loaded++;
            }
        }

        return loaded;
    }

    private int totalPercent(BudgetPlan plan) {
        int total = 0;

        for (int i = 0; i < plan.getCount(); i++) {
            total += plan.getPercent(i);
        }

        return total;
    }

    private void createDefaultTemplates(
            BudgetPlan hostel,
            BudgetPlan commuter) {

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

    // =========================================================
    // REPORT STORAGE
    // =========================================================

    public boolean saveReport(String fileName, String content) {
        if (fileName == null || fileName.isBlank() || content == null
                || fileName.contains("/") || fileName.contains("\\")
                || fileName.contains("..")) {
            return false;
        }

        try {
            Path path = Paths.get("data", fileName);
            Files.createDirectories(path.getParent());
            Files.writeString(path, content, StandardCharsets.UTF_8);
            return true;

        } catch (IOException | SecurityException
                 | IllegalArgumentException exception) {

            System.err.println("Unable to save report: "
                    + exception.getMessage());
            return false;
        }
    }
}