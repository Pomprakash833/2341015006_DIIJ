package model;

import java.sql.Date;

/** Represents a book loan transaction. */
public class Loan {
    private int loanId;
    private int memberId;
    private int bookId;
    private Date loanDate;
    private Date returnDate;
    // Denormalized display fields
    private String memberName;
    private String bookTitle;

    public int getLoanId()          { return loanId; }
    public int getMemberId()        { return memberId; }
    public int getBookId()          { return bookId; }
    public Date getLoanDate()       { return loanDate; }
    public Date getReturnDate()     { return returnDate; }
    public String getMemberName()   { return memberName; }
    public String getBookTitle()    { return bookTitle; }

    public void setLoanId(int id)           { this.loanId = id; }
    public void setMemberId(int id)         { this.memberId = id; }
    public void setBookId(int id)           { this.bookId = id; }
    public void setLoanDate(Date d)         { this.loanDate = d; }
    public void setReturnDate(Date d)       { this.returnDate = d; }
    public void setMemberName(String n)     { this.memberName = n; }
    public void setBookTitle(String t)      { this.bookTitle = t; }

    @Override
    public String toString() {
        return String.format("[%d] '%s' -> %s | Loaned:%s | Due:%s",
            loanId, bookTitle, memberName, loanDate,
            returnDate != null ? returnDate.toString() : "Not returned");
    }
}
