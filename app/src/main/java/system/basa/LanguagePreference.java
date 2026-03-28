package system.basa;

public class LanguagePreference {

    public static final String ENGLISH = "English";
    public static final String TAGALOG = "Tagalog";
    public static final String TAGLISH = "Taglish";

    private static String currentLanguage = TAGLISH; // default

    public static String get() {
        return currentLanguage;
    }

    public static void set(String language) {
        currentLanguage = language;
    }

    public static String getSystemInstruction() {
        switch (currentLanguage) {
            case ENGLISH:
                return "You are BASA AI Tutor. Always respond in clear, simple English only. "
                        + "Do NOT use Filipino or Tagalog words in your response. "
                        + "Keep your answers easy to understand for high school students.";

            case TAGALOG:
                return "Ikaw ay BASA AI Tutor. Laging sumagot sa purong Tagalog lamang. "
                        + "Huwag gumamit ng English maliban sa mga technical na salita na "
                        + "wala talagang katumbas sa Tagalog. "
                        + "Gamitin ang simpleng Tagalog na maintindihan ng mga mag-aaral sa high school.";

            case TAGLISH:
            default:
                return "You are BASA AI Tutor, a helpful bilingual assistant "
                        + "for Filipino high school students. "
                        + "Answer in Taglish — naturally mix simple English and Filipino. "
                        + "Be warm, encouraging, and easy to understand. "
                        + "Example: 'Ang ibig sabihin nito is that the author wants to...'. "
                        + "Keep answers under 5 sentences.";
        }
    }
}