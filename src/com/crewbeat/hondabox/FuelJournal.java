package com.crewbeat.hondabox;

import java.util.*;

/** A receipt is the purchase at a stop. A full tank closes one interval and starts the next. */
final class FuelJournal {
    static final class Entry {
        final String id, station, currency;
        final long at;
        final boolean full;
        final double litres;
        final Double km, price;

        Entry(String id, long at, boolean full, double litres, Double km, Double price, String currency, String station) {
            if (id == null || id.isEmpty() || at <= 0 || !valid(litres, 1000) || litres == 0
                    || km != null && !valid(km, 10000000) || price != null && !valid(price, 1000000))
                throw new IllegalArgumentException("Invalid receipt");
            this.id = id;
            this.at = at;
            this.full = full;
            this.litres = litres;
            this.km = km;
            this.price = price;
            this.currency = currency.trim();
            this.station = station.trim();
        }

        private static boolean valid(double n, double max) {
            return Double.isFinite(n) && n >= 0 && n <= max;
        }
    }

    static final class Interval {
        final Entry start, end;
        final int fills;
        final List<Entry> receipts;
        final double litres;
        final Double distance, consumption, costPer100;

        Interval(List<Entry> ordered, int first, int last) {
            start = ordered.get(first);
            end = ordered.get(last);
            fills = last - first;
            List<Entry> source = new ArrayList<>(ordered.subList(first,last+1));
            Collections.reverse(source);
            receipts = Collections.unmodifiableList(source);
            boolean mileage = start.km != null && end.km != null;
            boolean priced = !end.currency.isEmpty();
            double previous = mileage ? start.km : 0, used = 0, paid = 0;
            // The starting purchase establishes the level. Only later receipts count.
            for (int i = first + 1; i <= last; i++) {
                Entry e = ordered.get(i);
                used += e.litres;
                if (e.price == null || !end.currency.equalsIgnoreCase(e.currency)) priced = false;
                else paid += e.price * e.litres;
                if (e.km != null) {
                    if (e.km < previous) mileage = false;
                    previous = e.km;
                }
            }
            litres = used;
            distance = mileage && end.km > start.km ? end.km - start.km : null;
            consumption = distance == null ? null : used * 100 / distance;
            costPer100 = distance == null || !priced ? null : paid * 100 / distance;
        }
    }

    final List<Entry> receipts;
    final List<Interval> intervals;

    FuelJournal(Collection<Entry> entries) {
        ArrayList<Entry> ordered = new ArrayList<>(entries);
        // Same minute receipts retain their original timestamp and stable ID on edit.
        Collections.sort(ordered, Comparator.comparingLong((Entry e) -> e.at).thenComparing(e -> e.id));
        ArrayList<Interval> pairs = new ArrayList<>();
        int lastFull = -1;
        for (int i = 0; i < ordered.size(); i++) {
            if (!ordered.get(i).full) continue;
            if (lastFull >= 0) pairs.add(new Interval(ordered, lastFull, i));
            lastFull = i;
        }
        Collections.reverse(ordered);
        Collections.reverse(pairs);
        receipts = Collections.unmodifiableList(ordered);
        intervals = Collections.unmodifiableList(pairs);
    }
}
