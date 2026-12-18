package com.example.wybc.model;

import java.util.UUID;

public record Message(UUID id, String auteur, String contenu, String heure, boolean mine,
                      boolean supprime, UUID pieceId, String pieceNom) {}
