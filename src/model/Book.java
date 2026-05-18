package model;

/** Represents a book in the library catalog. */
public class Book {
    private int bookId;
    private String title;
    private String author;
    private String isbn;
    private boolean available;

    public Book() {}
    public Book(String title, String author, String isbn) {
        this.title = title; this.author = author; this.isbn = isbn; this.available = true;
    }

    public int getBookId()          { return bookId; }
    public String getTitle()        { return title; }
    public String getAuthor()       { return author; }
    public String getIsbn()         { return isbn; }
    public boolean isAvailable()    { return available; }

    public void setBookId(int id)       { this.bookId = id; }
    public void setTitle(String t)      { this.title = t; }
    public void setAuthor(String a)     { this.author = a; }
    public void setIsbn(String i)       { this.isbn = i; }
    public void setAvailable(boolean v) { this.available = v; }

    @Override
    public String toString() {
        return String.format("[%d] '%s' by %s | ISBN:%s | %s",
            bookId, title, author, isbn, available ? "Available" : "On Loan");
    }
}
