package uk.piggybank.price;

import java.util.Locale;

/**
 * The shops piggyBank knows. Anything else is OTHER, with the printed name kept on the receipt.
 */
public enum Store {
    TESCO("Tesco"),
    SAINSBURYS("Sainsbury's"),
    ASDA("Asda"),
    MORRISONS("Morrisons"),
    ALDI("Aldi"),
    LIDL("Lidl"),
    CO_OP("Co-op"),
    ICELAND("Iceland"),
    M_AND_S("M&S"),
    WAITROSE("Waitrose"),
    OTHER("Other shop");

    private final String displayName;

    Store(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }

    /**
     * Works out the shop from whatever a receipt or a person wrote: "TESCO STORES LTD",
     * "sainsburys", "Co-operative Food", "CO_OP". Unknown names give OTHER.
     */
    public static Store fromName(String name) {
        if (name == null) {
            return OTHER;
        }
        String lower = name.toLowerCase(Locale.ROOT);
        if (lower.contains("m&s")) {
            return M_AND_S;   // checked first, because the "&" is lost below
        }
        // Lower case with everything but letters removed: "Sainsbury's Local" -> "sainsburyslocal".
        String letters = lower.replaceAll("[^a-z]", "");
        if (letters.contains("tesco")) return TESCO;
        if (letters.contains("sainsbury")) return SAINSBURYS;
        if (letters.contains("asda")) return ASDA;
        if (letters.contains("morrison")) return MORRISONS;
        if (letters.contains("aldi")) return ALDI;
        if (letters.contains("lidl")) return LIDL;
        if (letters.contains("coop") || letters.contains("cooperative")) return CO_OP;
        if (letters.contains("iceland")) return ICELAND;
        if (letters.contains("marksandspencer") || letters.contains("marksspencer") || letters.equals("mands")) return M_AND_S;
        if (letters.contains("waitrose")) return WAITROSE;
        return OTHER;
    }
}
