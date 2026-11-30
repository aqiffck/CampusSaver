package campussaver.model;

public class SponsorUser extends User {

    public SponsorUser(String userId, String name, String baseCurrency) {
        super(userId, name, baseCurrency);
    }

    @Override
    public String getUserRole() {
        return "SPONSOR";
    }

    public String toFileFormat() {
        return getUserId() + "|SPONSOR|"
                + getName() + "|"
                + getBaseCurrency();
    }
}