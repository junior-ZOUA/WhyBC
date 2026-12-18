package com.example.wybc.model;

import java.util.UUID;

public record Groupe(UUID id, String nom, String type, String detail, int membres) {}
