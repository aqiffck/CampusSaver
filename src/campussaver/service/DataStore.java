package campussaver.service;

import campussaver.model.ExpenseTransaction;
import campussaver.model.SavingsGoal;
import campussaver.model.SavingsTransaction;
import campussaver.model.Transaction;
import campussaver.model.User;

/**
 * Loads and saves users, transactions and goals using FileService.
 * No printing and no Scanner. Bad lines are skipped and counted, never thrown.
 */
public class DataStore {
    public static final String USERS_FILE = "data/users.txt";
    public static final String TRANSACTIONS_FILE = "data/transactions.txt";
    public static final String GOALS_FILE = "data/goals.txt";

    private final FileService files = new FileService();

    /** Loads everything into the services. Returns how many lines were skipped as bad. */
    public int loadAll(UserService users, TransactionService tx) {
        int skipped = 0;
        if (users != null) {
            User[] loaded = files.loadUsers(USERS_FILE);
            for (int i = 0; i < loaded.length; i++) {
                if (!users.addLoadedUser(loaded[i])) skipped++;
            }
        }
        if (tx != null) {
            String[] goalLines = files.loadRecords(GOALS_FILE);
            for (int i = 0; i < goalLines.length; i++) {
                if (!tx.addLoadedGoal(parseGoal(goalLines[i]))) skipped++;
            }
            String[] txLines = files.loadRecords(TRANSACTIONS_FILE);
            for (int i = 0; i < txLines.length; i++) {
                if (!tx.addLoadedTransaction(parseTransaction(txLines[i]))) skipped++;
            }
        }
        BudgetService.setPlanCount(
             files.loadBudgets(BudgetService.getPlanUserIds(), BudgetService.getPlans()));
        return skipped;
    }

    /** Saves everything. Returns true only if all four files were written. */
    public boolean saveAll(UserService users, TransactionService tx) {
        if (users == null || tx == null) return false;
        boolean ok = files.saveUsers(USERS_FILE, users.getUsers());

        int n = tx.getTransactionCount();
        Transaction[] all = tx.getTransactions();
        String[] txLines = new String[n];
        for (int i = 0; i < n; i++) txLines[i] = all[i].toFileFormat();
        ok = files.saveRecords(TRANSACTIONS_FILE, txLines) && ok;

        int g = tx.getGoalCount();
        SavingsGoal[] goals = tx.getGoals();
        String[] goalLines = new String[g];
        for (int i = 0; i < g; i++) goalLines[i] = goals[i].toFileFormat();
        ok = files.saveRecords(GOALS_FILE, goalLines) && ok;
        ok = files.saveBudgets(BudgetService.getPlanUserIds(), BudgetService.getPlans(),
        BudgetService.getPlanCount()) && ok;
        return ok;
    }

    /** id|type|userId|cents|date|desc|category|isAcademic|goalName. Returns null if bad. */
    private static Transaction parseTransaction(String line) {
        if (line == null) return null;
        String[] f = line.split("\\|", -1);
        if (f.length != 9 || f[0].trim().isEmpty()) return null;
        try {
            long cents = Long.parseLong(f[3].trim());
            if (cents <= 0) return null;
            if ("EXPENSE".equals(f[1])) {
                if (!"true".equals(f[7]) && !"false".equals(f[7])) return null;
                return new ExpenseTransaction(f[0], f[2], cents, f[4], f[5], f[6],
                        Boolean.parseBoolean(f[7]));
            }
            if ("SAVINGS".equals(f[1])) {
                return new SavingsTransaction(f[0], f[2], cents, f[4], f[5], f[6], f[8]);
            }
        } catch (NumberFormatException e) {
            // fall through: bad number
        }
        return null;
    }

    /** goalId|userId|name|targetCents|savedCents. Returns null if bad. */
    private static SavingsGoal parseGoal(String line) {
        if (line == null) return null;
        String[] f = line.split("\\|", -1);
        if (f.length != 5 || f[0].trim().isEmpty()) return null;
        try {
            return new SavingsGoal(f[0], f[1], f[2],
                    Long.parseLong(f[3].trim()), Long.parseLong(f[4].trim()));
        } catch (IllegalArgumentException e) {
            return null; // covers bad numbers and target <= 0
        }
    }
}