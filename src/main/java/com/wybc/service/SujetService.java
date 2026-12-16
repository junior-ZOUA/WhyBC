package com.wybc.service;

import com.wybc.model.Data;
import com.wybc.repository.SujetDao;

import java.util.List;

/**
 * Couche service : décision « base disponible » ou « données de démo ».
 * Le contrôleur appelle uniquement cette couche, jamais le DAO directement.
 */
public final class SujetService {

    private final SujetDao dao = new SujetDao();

    /**
     * Sujets pour l'écran Bibliothèque.
     * @param idUtilisateur identifiant BD de l'utilisateur connecté, ou null pour le mode démo
     */
    public List<Data.Sujet> sujets(String idUtilisateur) {
        if (idUtilisateur == null) {
            return Data.SUJETS;                       // mode démonstration hors ligne
        }
        try {
            List<Data.Sujet> depuisBd = dao.listerSujets(idUtilisateur);
            return depuisBd.isEmpty() ? Data.SUJETS : depuisBd;
        } catch (Exception e) {
            // Base absente : on ne fait pas planter l'interface, on retombe sur la démo.
            System.err.println("BD indisponible : " + e.getMessage());
            return Data.SUJETS;
        }
    }
}
