package com.example.todayeatwhat;

public class CalendarDay {

    public String date; // yyyy-M-d
    public boolean isCurrentMonth = true;
    public int dayNumber;

    public boolean hasBreakfast;
    public boolean hasLunch;
    public boolean hasDinner;

    public CalendarDay(String date, int dayNumber) {
        this.date = date;
        this.dayNumber = dayNumber;
    }

}