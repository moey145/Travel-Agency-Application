package travelagency.model;

import java.math.BigDecimal;

/** A one-way flight between two countries. */
public record Flight(long id, String airline, int number, String from, String to, BigDecimal price) {

    /** The airline and flight number, for example "Qantas 584". */
    public String code() {
        return airline + " " + number;
    }

    public boolean connects(String origin, String destination) {
        return from.equals(origin) && to.equals(destination);
    }
}
