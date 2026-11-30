package campussaver.service;

import campussaver.model.AdminUser;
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

    // Save plain text records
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
            System.err.println("Unable to save data: " + exception.getMessage());
            return false;
        }
    }

    // Load plain text records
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
            System.err.println("Unable to read data: " + exception.getMessage());
            return new String[0];
        }

        String[] records = new String[count];
        int index = 0;

        try (BufferedReader reader = Files.newBufferedReader(
                path, StandardCharsets.UTF_8)) {

            String line;

            while ((line = reader.readLine()) != null) {
                if (!line.isBlank()) {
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

    // Save actual user objects
    public boolean saveUsers(String filePath, User[] users) {
        if (users == null) {
            return false;
        }

        String[] records = new String[users.length];
        int count = 0;

        for (User user : users) {
            if (user instanceof StudentUser) {
                records[count++] = ((StudentUser) user).toFileFormat();

            } else if (user instanceof AdminUser) {
                records[count++] = ((AdminUser) user).toFileFormat();

            } else if (user instanceof SponsorUser) {
                records[count++] = ((SponsorUser) user).toFileFormat();
            }
        }

        String[] validRecords = new String[count];

        for (int i = 0; i < count; i++) {
            validRecords[i] = records[i];
        }

        return saveRecords(filePath, validRecords);
    }

    // Load actual user objects
    public User[] loadUsers(String filePath) {
        String[] records = loadRecords(filePath);
        User[] loadedUsers = new User[records.length];
        int count = 0;

        for (String record : records) {
            String[] fields = record.split("\\|", -1);

            try {
                if (fields.length == 5 && "ADMIN".equals(fields[1])) {

                    loadedUsers[count++] = new AdminUser(
                            fields[0], fields[2], fields[3], fields[4]);

                } else if (fields.length == 8 && "STUDENT".equals(fields[1])) {

                    // Validate scholarship value

                    if (!"true".equalsIgnoreCase(fields[5])

                            && !"false".equalsIgnoreCase(fields[5])) {

                        throw new IllegalArgumentException("Invalid scholarship value");

                    }

                    StudentUser student = new StudentUser(
                            fields[0],
                            fields[2],
                            fields[3],
                            fields[4],
                            Boolean.parseBoolean(fields[5]),
                            Long.parseLong(fields[6]));

                    student.setSponsorId(fields[7]);
                    loadedUsers[count++] = student;

                } else if (fields.length == 4 && "SPONSOR".equals(fields[1])) {

                    loadedUsers[count++] = new SponsorUser(
                            fields[0], fields[2], fields[3]);
                }

            } catch (IllegalArgumentException exception) {
                System.err.println("Skipping malformed user record: " + record);
            }
        }

        User[] result = new User[count];

        for (int i = 0; i < count; i++) {
            result[i] = loadedUsers[i];
        }

        return result;
    }
}