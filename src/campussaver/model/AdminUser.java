package campussaver.model;

public class AdminUser extends User {

    private String department;

    public AdminUser(String userId, String name, String baseCurrency,
                     String department) {
        super(userId, name, baseCurrency);
        this.department = department;
    }

    public String getDepartment() {
        return department;
    }

    public void setDepartment(String department) {
        this.department = department;
    }

    @Override
    public String getUserRole() {
        return "ADMIN";
    }

    public String toFileFormat() {
        return getUserId() + "|ADMIN|" + getName() + "|"
                + getBaseCurrency() + "|" + department;
    }
}