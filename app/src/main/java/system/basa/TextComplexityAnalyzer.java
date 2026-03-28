package system.basa;

public class TextComplexityAnalyzer {

    /**
     * Analyzes article text and returns struggle probability (0.0 - 1.0)
     * Based on: word count, sentence length, vocabulary difficulty, readability index
     */
    public static double predictStruggleProbability(String articleText,
                                                    int studentDiagnosticScore,
                                                    String studentLevel) {
        if (articleText == null || articleText.isEmpty()) return 0.0;

        // ─── Extract text complexity features ──────────────────────────────
        double avgWordLength = calculateAvgWordLength(articleText);
        double avgSentenceLength = calculateAvgSentenceLength(articleText);
        double fleschKincaidGrade = calculateFleschKincaidGrade(articleText);
        double vocabularyDensity = calculateVocabularyDensity(articleText);

        // ─── Normalize features (0-1 scale) ───────────────────────────────
        double normWordLength = Math.min(avgWordLength / 7.0, 1.0);  // avg English word ≈ 4.7 chars
        double normSentenceLength = Math.min(avgSentenceLength / 20.0, 1.0);
        double normGradeLevel = Math.min(fleschKincaidGrade / 12.0, 1.0);
        double normVocab = vocabularyDensity;

        // ─── Inverse student competence (lower score = higher struggle risk) ──
        double studentCompetence = studentDiagnosticScore / 100.0;

        // ─── Random Forest-inspired decision (simplified) ────────────────────
        // Real RF would use 100s of trees; this is a 3-tree ensemble
        double tree1_prediction = predictTree1(normWordLength, normSentenceLength, studentCompetence);
        double tree2_prediction = predictTree2(normGradeLevel, normVocab, studentCompetence);
        double tree3_prediction = predictTree3(avgWordLength, fleschKincaidGrade, studentDiagnosticScore);

        // Average the 3 trees
        double ensembleScore = (tree1_prediction + tree2_prediction + tree3_prediction) / 3.0;

        // Level-specific adjustment
        double levelAdjustment = getLevelAdjustment(studentLevel);

        return Math.max(0.0, Math.min(1.0, ensembleScore * levelAdjustment));
    }

    // ── Tree 1: Word & Sentence Complexity ─────────────────────────────────
    private static double predictTree1(double normWordLen, double normSentLen, double competence) {
        double complexity = (normWordLen + normSentLen) / 2.0;
        double risk = complexity * (1.0 - competence);
        return risk > 0.5 ? 0.7 : 0.3;
    }

    // ── Tree 2: Grade Level & Vocabulary ───────────────────────────────────
    private static double predictTree2(double gradeLevel, double vocabDensity, double competence) {
        if (gradeLevel > 0.7 && vocabDensity > 0.6) {
            return competence < 0.5 ? 0.8 : 0.4;
        } else if (gradeLevel < 0.3 && vocabDensity < 0.4) {
            return 0.1;
        }
        return 0.5;
    }

    // ── Tree 3: Absolute Complexity ────────────────────────────────────────
    private static double predictTree3(double avgWordLen, double gradeLevel, int score) {
        double complexity = (avgWordLen + gradeLevel) / 2.0;
        if (complexity > 6.5 && score < 70) return 0.85;
        if (complexity < 4.0) return 0.1;
        return 0.45;
    }

    // ── Text Analysis Methods ──────────────────────────────────────────────
    private static double calculateAvgWordLength(String text) {
        String[] words = text.trim().split("\\s+");
        if (words.length == 0) return 0;
        int totalChars = 0;
        for (String word : words) {
            totalChars += word.replaceAll("[^a-zA-Z]", "").length();
        }
        return (double) totalChars / words.length;
    }

    private static double calculateAvgSentenceLength(String text) {
        String[] sentences = text.split("[.!?]+");
        if (sentences.length == 0) return 0;
        int totalWords = 0;
        for (String sentence : sentences) {
            totalWords += sentence.trim().split("\\s+").length;
        }
        return (double) totalWords / sentences.length;
    }

    /**
     * Flesch-Kincaid Grade Level:
     * (0.39 × words/sentences) + (11.8 × syllables/words) - 15.59
     */
    private static double calculateFleschKincaidGrade(String text) {
        int words = text.split("\\s+").length;
        int sentences = text.split("[.!?]+").length;
        int syllables = countSyllables(text);

        if (words == 0 || sentences == 0) return 0;

        double grade = (0.39 * (words / (double) sentences))
                + (11.8 * (syllables / (double) words))
                - 15.59;

        return Math.max(0, Math.min(grade / 12.0, 1.0)); // normalize 0-12 → 0-1
    }

    private static int countSyllables(String text) {
        int count = 0;
        String[] words = text.toLowerCase().split("\\s+");
        for (String word : words) {
            word = word.replaceAll("[^a-z]", "");
            if (word.length() <= 3) {
                count++;
                continue;
            }
            word = word.replaceAll("(?:[^laeiouy]es|ed|[^laeiouy]e)$", "");
            word = word.replaceAll("^y", "");
            String[] vowelGroups = word.split("[^aeiouy]+");
            for (String group : vowelGroups) {
                if (!group.isEmpty()) count++;
            }
        }
        return Math.max(1, count);
    }

    private static double calculateVocabularyDensity(String text) {
        String[] words = text.split("\\s+");
        java.util.Set<String> uniqueWords = new java.util.HashSet<>();
        for (String word : words) {
            uniqueWords.add(word.toLowerCase().replaceAll("[^a-z]", ""));
        }
        return (double) uniqueWords.size() / words.length;
    }

    private static double getLevelAdjustment(String studentLevel) {
        if (studentLevel == null) return 1.0;
        switch (studentLevel.toLowerCase()) {
            case "easy":   return 0.7;   // Less struggle expected at easy level
            case "medium": return 1.0;   // Baseline
            case "hard":   return 1.3;   // Higher struggle risk at hard level
            default:       return 1.0;
        }
    }
}