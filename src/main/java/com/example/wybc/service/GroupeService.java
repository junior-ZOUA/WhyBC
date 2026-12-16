package com.example.wybc.service;

import com.example.wybc.model.Groupe;
import com.example.wybc.repository.GroupeRepository;

import java.util.List;
import java.util.Optional;

public final class GroupeService {
    private final GroupeRepository repository;

    public GroupeService(GroupeRepository repository) {
        this.repository = repository;
    }

    public List<Groupe> findAll() {
        return repository.findAll();
    }

    public List<String> availableContacts() {
        return repository.availableContacts();
    }

    public List<Groupe> filterByType(String filter) {
        return repository.findAll().stream()
                .filter(g -> filter == null || filter.equals("Tous") || g.type().equals(filter))
                .toList();
    }

    public long countByType(String filter) {
        return filterByType(filter).size();
    }

    public Optional<String> create(String rawName, String type) {
        return create(rawName, type, List.of());
    }

    public Optional<String> create(String rawName, String type, List<String> selectedMembers) {
        if (rawName == null || rawName.isBlank()) {
            return Optional.of("Indique un nom unique non vide.");
        }
        String cleanName = rawName.strip();
        if (repository.existsByNameIgnoreCase(cleanName)) {
            return Optional.of("Ce nom de groupe existe déjà.");
        }
        List<String> members = selectedMembers == null ? List.of() : List.copyOf(selectedMembers);
        int totalMembers = Math.max(1, members.size() + 1);
        String detail = type.equals("Projet") ? "Projet · " + totalMembers + " membres" : type + " · " + totalMembers + " membres";
        repository.add(new Groupe(cleanName, type, detail, totalMembers, members));
        return Optional.empty();
    }

    public int memberCountFor(String groupName) {
        return repository.findAll().stream()
                .filter(g -> g.nom().equals(groupName))
                .mapToInt(Groupe::membres)
                .findFirst()
                .orElse(2);
    }
}
