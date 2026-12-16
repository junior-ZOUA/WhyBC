package com.example.wybc.service;

import com.example.wybc.model.AppState;
import com.example.wybc.model.Sujet;
import com.example.wybc.repository.SujetRepository;

import java.text.Collator;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class SujetService {
    private final SujetRepository repository;

    public SujetService(SujetRepository repository) {
        this.repository = repository;
    }

    public List<Sujet> findAll() {
        return repository.findAll();
    }

    public List<Sujet> findByLevel(String level) {
        return repository.findAll().stream()
                .filter(s -> s.niveau().equals(level))
                .toList();
    }

    public long countWithCorrection(List<Sujet> list) {
        return list.stream().filter(Sujet::corrige).count();
    }

    public long countPendingCorrection() {
        return repository.findAll().stream().filter(s -> !s.corrige()).count();
    }

    public List<Sujet> search(String query, String level, String type, String year, boolean sortByTitle) {
        String q = query == null ? "" : query.toLowerCase().trim();
        Comparator<Sujet> order = sortByTitle
                ? Comparator.comparing(Sujet::titre, Collator.getInstance(Locale.FRENCH))
                : Comparator.comparingInt(Sujet::annee).reversed();

        return repository.findAll().stream()
                .filter(s -> (s.titre() + " " + s.matiere() + " " + s.niveau() + " " + s.annee() + " " + s.auteur())
                        .toLowerCase().contains(q))
                .filter(s -> level == null || level.startsWith("Tous") || s.niveau().equals(level))
                .filter(s -> type == null || type.equals("Tous") || (type.equals("Sujet") ? s.sujet() : s.corrige()))
                .filter(s -> year == null || year.equals("Toutes") || String.valueOf(s.annee()).equals(year))
                .sorted(order)
                .toList();
    }

    public void save(AppState state, Sujet existing, Sujet updated) {
        if (existing == null || !repository.replace(existing, updated)) {
            repository.addFirst(updated);
            state.setTeacherBanner("« " + updated.titre() + " » publié (" + updated.type() + ")");
        } else {
            state.setTeacherBanner("« " + updated.titre() + " » mis à jour");
        }
    }

    public Sujet markDownloaded(Sujet sujet) {
        Sujet updated = sujet.withDownloaded(true);
        repository.replace(sujet, updated);
        return updated;
    }
}
