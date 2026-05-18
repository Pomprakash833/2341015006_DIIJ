package model;

/** Represents a library member. */
public class Member {
    private int memberId;
    private String name;
    private String email;
    private int activeLoans;

    public Member() {}
    public Member(String name, String email) { this.name = name; this.email = email; }

    public int getMemberId()        { return memberId; }
    public String getName()         { return name; }
    public String getEmail()        { return email; }
    public int getActiveLoans()     { return activeLoans; }

    public void setMemberId(int id) { this.memberId = id; }
    public void setName(String n)   { this.name = n; }
    public void setEmail(String e)  { this.email = e; }
    public void setActiveLoans(int l){ this.activeLoans = l; }

    @Override
    public String toString() {
        return String.format("[%d] %s <%s> Loans:%d", memberId, name, email, activeLoans);
    }
}
