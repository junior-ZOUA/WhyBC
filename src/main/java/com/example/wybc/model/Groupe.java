package com.example.wybc.model;

import java.util.List;

public record Groupe(String nom, String type, String detail, int membres, List<String> participants) {
    public Groupe(String nom, String type, String detail, int membres) {
        this(nom, type, detail, membres, List.of());
    }
}
