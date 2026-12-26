package com.crewbeat.hondabox;

import com.crewbeat.hondabox.FuelJournal.Entry;
import com.crewbeat.hondabox.FuelJournal.Interval;
import java.util.*;

public final class FuelJournalTests {
    private static int checks;
    private static void check(boolean pass, String name) {
        if (!pass) throw new AssertionError(name);
        checks++;
    }
    private static Entry row(long time, boolean full, double litres, Double km) {
        return new Entry("id"+time, time, full, litres, km, 60., "RUB", "");
    }
    private static Interval pair(Entry... e) {
        return new FuelJournal(Arrays.asList(e)).intervals.get(0);
    }
    public static void main(String[] args) {
        Entry earlier = row(1, false, 50, 100.);
        Entry start = row(2, true, 55, 1000.);
        Entry top = row(3, false, 15, null);
        Entry finish = row(4, true, 25.8, 1510.);
        Entry next = row(5, true, 40, 1910.);
        List<Entry> data = new ArrayList<>(Arrays.asList(top, earlier, start));
        check(new FuelJournal(data).intervals.isEmpty(), "wait for second full");
        data.add(0, finish);
        Interval last = new FuelJournal(data).intervals.get(0);
        check(last.litres == 40.8 && last.distance == 510 && last.fills == 2, "exclude opening purchase, include top-up");
        check(Math.abs(last.consumption - 8) < 1e-8 && last.costPer100 == 480, "actual consumption and cost");
        check(last.receipts.equals(Arrays.asList(finish,top,start)), "breakdown shows both boundaries and every partial");
        data.add(next);
        FuelJournal journal = new FuelJournal(data);
        check(journal.receipts.get(0) == next && journal.intervals.size() == 2, "newest first");
        check(journal.intervals.get(0).consumption == 10 && journal.intervals.get(1).end == finish, "independent intervals");
        data.set(0, row(4, false, 25.8, 1510.));
        journal = new FuelJournal(data);
        check(journal.intervals.size() == 1 && journal.intervals.get(0).litres == 80.8, "edit full to partial joins intervals");
        data.remove(0);
        check(new FuelJournal(data).intervals.get(0).litres == 55, "delete recomputes");
        check(pair(start, row(3, false, 10, 1040.), finish).litres == 35.8, "changed litres");
        check(pair(start, row(4, true, 20, null)).consumption == null, "missing distance");
        check(pair(start, row(4, true, 20, 1000.)).consumption == null, "zero distance");
        check(pair(start, row(4, true, 20, 999.)).consumption == null, "backwards odometer");
        check(pair(start, row(3, false, 10, 1800.), finish).consumption == null, "inconsistent partial reading");
        check(new FuelJournal(Arrays.asList(start,row(3,true,50,null),finish)).intervals.get(0).consumption == null, "never bridge a missing full reading");
        Entry euro = new Entry("a", 3, false, 12, null, 1.8, "EUR", "Station");
        check(pair(start,euro,finish).costPer100 == null && pair(start,euro,finish).consumption != null,"no currency mixing");
        Entry unpriced = new Entry("b", 3, false, 10, null, null, "RUB", "");
        check(pair(start,unpriced,finish).costPer100 == null, "no invented cost");
        for (double bad : new double[]{-1, 0, Double.NaN, Double.POSITIVE_INFINITY, 1001}) {
            try { row(2, true, bad, 10.); throw new AssertionError("accepted bad litres"); }
            catch (IllegalArgumentException expected) { checks++; }
        }
        System.out.println("PASS " + checks + " fuel journal checks");
    }
}
