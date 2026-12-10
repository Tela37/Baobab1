package td.teladoum.baobab.data.repository;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import td.teladoum.baobab.R;
import td.teladoum.baobab.data.model.Livre;
import td.teladoum.baobab.data.model.QuizQuestion;
import td.teladoum.baobab.data.model.StudentProgress;
import td.teladoum.baobab.firebase.FirebaseHelper;

/**
 * Repository pour "Baobab Learning" (Bibliothèque numérique, Annales, Favoris, Quiz, Progression).
 */
public class LearningRepository {

    private static final Map<String, Livre> livreCache = new ConcurrentHashMap<>();
    private final Context context;

    public LearningRepository(Context context) {
        this.context = context != null ? context.getApplicationContext() : null;
        preloadSampleData();
    }

    private void preloadSampleData() {
        if (livreCache.isEmpty() && context != null) {
            // Livres, cours et annales avec liens de lecture PDF open source disponibles
            String defaultPdf = "https://www.w3.org/WAI/ER/tests/xhtml/testfiles/resources/pdf/dummy.pdf";
            livreCache.put("livre_1", new Livre("livre_1", context.getString(R.string.learning_book_1_title), context.getString(R.string.learning_book_1_author), context.getString(R.string.learning_book_1_level), context.getString(R.string.learning_book_1_subject), context.getString(R.string.learning_book_1_type), defaultPdf, "https://images.unsplash.com/photo-1543002588-bfa74002ed7e", ""));
            livreCache.put("livre_2", new Livre("livre_2", context.getString(R.string.learning_book_2_title), context.getString(R.string.learning_book_2_author), context.getString(R.string.learning_book_2_level), context.getString(R.string.learning_book_2_subject), context.getString(R.string.learning_book_2_type), defaultPdf, "https://images.unsplash.com/photo-1497633762265-9d179a990aa6", ""));
            livreCache.put("livre_3", new Livre("livre_3", context.getString(R.string.learning_book_3_title), context.getString(R.string.learning_book_3_author), context.getString(R.string.learning_book_3_level), context.getString(R.string.learning_book_3_subject), context.getString(R.string.learning_book_3_type), defaultPdf, "https://images.unsplash.com/photo-1532012197267-da84d127e765", ""));
            livreCache.put("livre_4", new Livre("livre_4", context.getString(R.string.learning_book_4_title), context.getString(R.string.learning_book_4_author), context.getString(R.string.learning_book_4_level), context.getString(R.string.learning_book_4_subject), context.getString(R.string.learning_book_4_type), defaultPdf, "https://images.unsplash.com/photo-1507842217343-583bb7270b66", ""));
            livreCache.put("livre_5", new Livre("livre_5", context.getString(R.string.learning_book_5_title), context.getString(R.string.learning_book_5_author), context.getString(R.string.learning_book_5_level), context.getString(R.string.learning_book_5_subject), context.getString(R.string.learning_book_5_type), defaultPdf, "https://images.unsplash.com/photo-1457369804613-52c61a468e7d", ""));
        }
    }

    public List<Livre> getAllLivres() {
        return new ArrayList<>(livreCache.values());
    }

    public List<Livre> getLivresByNiveau(String niveau) {
        List<Livre> result = new ArrayList<>();
        for (Livre l : livreCache.values()) {
            if (niveau == null || niveau.equalsIgnoreCase("TOUT") || niveau.equalsIgnoreCase(l.getNiveau())) {
                result.add(l);
            }
        }
        return result;
    }

    public List<Livre> getLivresByMatiere(String matiere) {
        List<Livre> result = new ArrayList<>();
        for (Livre l : livreCache.values()) {
            if (matiere == null || matiere.equalsIgnoreCase("TOUT") || matiere.equalsIgnoreCase(l.getMatiere())) {
                result.add(l);
            }
        }
        return result;
    }

    public List<Livre> getFavoriteLivres() {
        List<Livre> result = new ArrayList<>();
        for (Livre l : livreCache.values()) {
            if (l.isFavorite()) result.add(l);
        }
        return result;
    }

    public void toggleFavorite(String livreId) {
        Livre l = livreCache.get(livreId);
        if (l != null) {
            l.setFavorite(!l.isFavorite());
        }
    }

    public void addLivre(Livre livre, Runnable onSuccess) {
        if (livre == null) return;
        livreCache.put(livre.getId(), livre);

        try {
            FirebaseHelper.getInstance().getRealtimeDb().getReference("livres").child(livre.getId())
                    .setValue(livre)
                    .addOnSuccessListener(aVoid -> {
                        if (onSuccess != null) onSuccess.run();
                    })
                    .addOnFailureListener(e -> {
                        if (onSuccess != null) onSuccess.run();
                    });
        } catch (Exception e) {
            if (onSuccess != null) onSuccess.run();
        }
    }

    public List<QuizQuestion> getSampleQuizzes(String matiere) {
        List<QuizQuestion> questions = new ArrayList<>();
        if (context == null) return questions;
        questions.add(new QuizQuestion("q1", context.getString(R.string.quiz_q1_text), List.of(context.getString(R.string.quiz_q1_opt1), context.getString(R.string.quiz_q1_opt2), context.getString(R.string.quiz_q1_opt3), context.getString(R.string.quiz_q1_opt4)), 0, context.getString(R.string.quiz_q1_explanation), context.getString(R.string.subject_math), context.getString(R.string.level_lycee)));
        questions.add(new QuizQuestion("q2", context.getString(R.string.quiz_q2_text), List.of(context.getString(R.string.quiz_q2_opt1), context.getString(R.string.quiz_q2_opt2), context.getString(R.string.quiz_q2_opt3), context.getString(R.string.quiz_q2_opt4)), 1, context.getString(R.string.quiz_q2_explanation), context.getString(R.string.subject_history), context.getString(R.string.level_college)));
        questions.add(new QuizQuestion("q3", context.getString(R.string.quiz_q3_text), List.of(context.getString(R.string.quiz_q3_opt1), context.getString(R.string.quiz_q3_opt2), context.getString(R.string.quiz_q3_opt3), context.getString(R.string.quiz_q3_opt4)), 1, context.getString(R.string.quiz_q3_explanation), context.getString(R.string.subject_physics), context.getString(R.string.level_lycee)));
        return questions;
    }

    public StudentProgress getStudentProgress(int userId) {
        // Simulation du tableau de bord étudiant
        return new StudentProgress(userId, 25, 12, 1080, 35);
    }
}
