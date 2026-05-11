package edu.urgence.services;

import edu.urgence.entities.Resultats;
import edu.urgence.utils.Myconnection;

import java.sql.*;
import java.util.*;

public class ResultatService {

    private Connection cnx;

    public ResultatService() {
        cnx = Myconnection.getInstance().getConnection();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // INSERT (id_resultat auto-increment en BD, non fourni ici)
    // ─────────────────────────────────────────────────────────────────────────
    public void ajouter(Resultats r) {
        String sql = "INSERT INTO resultats (id_demande, compte_rendu_texte, fichier_joint, etat, score_gravite, niveau_gravite, recommandation) VALUES (?, ?, ?, ?, ?, ?, ?)";
        try {
            PreparedStatement ps = cnx.prepareStatement(sql);
            ps.setInt(1, r.getIdDemande());
            ps.setString(2, r.getCompteRendu());
            ps.setString(3, r.getFichierJoint() != null ? r.getFichierJoint() : "");
            ps.setString(4, r.getEtat() != null ? r.getEtat() : "Propre");
            ps.setInt(5, r.getScoreGravite());
            ps.setString(6, r.getNiveauGravite() != null ? r.getNiveauGravite() : "Faible");
            ps.setString(7, r.getRecommandation() != null ? r.getRecommandation() : "");
            ps.executeUpdate();
            System.out.println("Résultat ajouté avec succès !");
        } catch (SQLException e) {
            System.out.println("Erreur ajout : " + e.getMessage());
            throw new RuntimeException(e.getMessage(), e);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // ComboBox : retourne id_demande → "Nom Prénom (type_examen)"
    // avec fallback si les JOINs échouent
    // ─────────────────────────────────────────────────────────────────────────
    public LinkedHashMap<Integer, String> getDemandesAvecPatients() {
        LinkedHashMap<Integer, String> map = new LinkedHashMap<>();
        String sql = "SELECT ed.id_demande, ed.type_examen, p.nom, p.prenom " +
                "FROM examens_demandes ed " +
                "JOIN consultations c ON ed.id_consultation = c.id_consultation " +
                "JOIN admissions    a ON c.id_admission     = a.id_admission " +
                "JOIN patients      p ON a.id_patient       = p.id_patient " +
                "ORDER BY ed.id_demande";
        try (Statement st = cnx.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                int id = rs.getInt("id_demande");
                String label = rs.getString("nom") + " " + rs.getString("prenom")
                        + " — " + rs.getString("type_examen");
                map.put(id, label);
            }
            if (!map.isEmpty()) return map;
        } catch (SQLException e) {
            System.err.println("❌ getDemandesAvecPatients (JOIN) : " + e.getMessage());
        }
        // Fallback : ids depuis examens_demandes uniquement
        String sql2 = "SELECT id_demande, type_examen FROM examens_demandes ORDER BY id_demande";
        try (Statement st = cnx.createStatement();
             ResultSet rs = st.executeQuery(sql2)) {
            while (rs.next()) {
                int id = rs.getInt("id_demande");
                map.put(id, "Demande #" + id + " — " + rs.getString("type_examen"));
            }
        } catch (SQLException e) {
            System.err.println("❌ getDemandesAvecPatients (fallback) : " + e.getMessage());
        }
        return map;
    }

    /**
     * Retourne UNIQUEMENT les examens avec statut = 'Realise'
     * ET qui n'ont pas encore de résultat dans la table resultats.
     * C'est cette liste qui alimente la ComboBox dans AjouterResultat.
     */
    public LinkedHashMap<Integer, String> getDemandesRealisees() {
        LinkedHashMap<Integer, String> map = new LinkedHashMap<>();

        // Essai avec JOIN patient + exclusion des examens déjà traités
        String sql = "SELECT ed.id_demande, ed.type_examen, p.nom, p.prenom " +
                "FROM examens_demandes ed " +
                "JOIN consultations c ON ed.id_consultation = c.id_consultation " +
                "JOIN admissions    a ON c.id_admission     = a.id_admission " +
                "JOIN patients      p ON a.id_patient       = p.id_patient " +
                "WHERE ed.statut = 'Realise' " +
                "  AND NOT EXISTS ( " +
                "      SELECT 1 FROM resultats r WHERE r.id_demande = ed.id_demande " +
                "  ) " +
                "ORDER BY ed.id_demande";
        try (Statement st = cnx.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                int id = rs.getInt("id_demande");
                String label = rs.getString("nom") + " " + rs.getString("prenom")
                        + " — " + rs.getString("type_examen");
                map.put(id, label);
            }
            if (!map.isEmpty()) return map;
        } catch (SQLException e) {
            System.err.println("❌ getDemandesRealisees (JOIN) : " + e.getMessage());
        }

        // Fallback sans JOIN patient
        String sql2 = "SELECT id_demande, type_examen FROM examens_demandes " +
                "WHERE statut = 'Realise' " +
                "  AND NOT EXISTS ( " +
                "      SELECT 1 FROM resultats r WHERE r.id_demande = examens_demandes.id_demande " +
                "  ) " +
                "ORDER BY id_demande";
        try (Statement st = cnx.createStatement();
             ResultSet rs = st.executeQuery(sql2)) {
            while (rs.next()) {
                int id = rs.getInt("id_demande");
                map.put(id, "Demande #" + id + " — " + rs.getString("type_examen"));
            }
        } catch (SQLException e) {
            System.err.println("❌ getDemandesRealisees (fallback) : " + e.getMessage());
        }
        return map;
    }

    // Récupère le nom du patient pour un id_demande donné (pour Modifier/Supprimer)
    public String getNomPatientByDemande(int idDemande) {
        String sql = "SELECT p.nom, p.prenom " +
                "FROM examens_demandes ed " +
                "JOIN consultations c ON ed.id_consultation = c.id_consultation " +
                "JOIN admissions    a ON c.id_admission     = a.id_admission " +
                "JOIN patients      p ON a.id_patient       = p.id_patient " +
                "WHERE ed.id_demande = ?";
        try (PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, idDemande);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) return rs.getString("nom") + " " + rs.getString("prenom");
        } catch (SQLException e) {
            System.err.println("❌ getNomPatientByDemande : " + e.getMessage());
        }
        return null;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // UPDATE
    // ─────────────────────────────────────────────────────────────────────────
    public void modifier(Resultats r) {
        String sql = "UPDATE resultats SET id_demande=?, compte_rendu_texte=?, fichier_joint=?, score_gravite=?, niveau_gravite=?, recommandation=? WHERE id_resultat=?";
        try {
            PreparedStatement ps = cnx.prepareStatement(sql);
            ps.setInt(1, r.getIdDemande());
            ps.setString(2, r.getCompteRendu());
            ps.setString(3, r.getFichierJoint());
            ps.setInt(4, r.getScoreGravite());
            ps.setString(5, r.getNiveauGravite() != null ? r.getNiveauGravite() : "Faible");
            ps.setString(6, r.getRecommandation() != null ? r.getRecommandation() : "");
            ps.setInt(7, r.getIdResultat());
            ps.executeUpdate();
            System.out.println("Résultat modifié avec succès !");
        } catch (SQLException e) {
            System.out.println("Erreur modification : " + e.getMessage());
        }
    }

    /** Met à jour uniquement les colonnes de gravité (score, niveau, recommandation) */
    public void mettreAJourScore(int idResultat, int score, String niveau, String recommandation) {
        String sql = "UPDATE resultats SET score_gravite=?, niveau_gravite=?, recommandation=? WHERE id_resultat=?";
        try (PreparedStatement ps = cnx.prepareStatement(sql)) {
            ps.setInt(1, score);
            ps.setString(2, niveau);
            ps.setString(3, recommandation);
            ps.setInt(4, idResultat);
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("Erreur mettreAJourScore : " + e.getMessage());
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // DELETE
    // ─────────────────────────────────────────────────────────────────────────
    public void supprimer(int idResultat) {
        String sql = "DELETE FROM resultats WHERE id_resultat=?";
        try {
            PreparedStatement ps = cnx.prepareStatement(sql);
            ps.setInt(1, idResultat);
            ps.executeUpdate();
            System.out.println("Résultat supprimé avec succès !");
        } catch (SQLException e) {
            System.out.println("Erreur suppression : " + e.getMessage());
        }
    }

    /** Supprime plusieurs résultats en une seule transaction */
    public void supprimerResultats(List<Integer> ids) {
        if (ids == null || ids.isEmpty()) return;
        String sql = "DELETE FROM resultats WHERE id_resultat=?";
        try {
            cnx.setAutoCommit(false);
            try (PreparedStatement ps = cnx.prepareStatement(sql)) {
                for (int id : ids) {
                    ps.setInt(1, id);
                    ps.addBatch();
                }
                ps.executeBatch();
                cnx.commit();
                System.out.println("✅ " + ids.size() + " résultat(s) supprimé(s).");
            } catch (SQLException e) {
                cnx.rollback();
                throw e;
            } finally {
                cnx.setAutoCommit(true);
            }
        } catch (SQLException e) {
            System.err.println("❌ Erreur suppression multiple : " + e.getMessage());
            throw new RuntimeException(e.getMessage(), e);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // SELECT ALL avec JOIN pour obtenir le nom du patient
    // ─────────────────────────────────────────────────────────────────────────
    public List<Resultats> afficher() {
        List<Resultats> list = new ArrayList<>();
        // Essai avec JOIN patient
        String sql = "SELECT r.*, p.nom, p.prenom " +
                "FROM resultats r " +
                "LEFT JOIN examens_demandes ed ON r.id_demande       = ed.id_demande " +
                "LEFT JOIN consultations    c  ON ed.id_consultation = c.id_consultation " +
                "LEFT JOIN admissions       a  ON c.id_admission     = a.id_admission " +
                "LEFT JOIN patients         p  ON a.id_patient       = p.id_patient";
        try {
            Statement st = cnx.createStatement();
            ResultSet rs = st.executeQuery(sql);
            while (rs.next()) {
                Resultats r = new Resultats();
                r.setIdResultat(rs.getInt("id_resultat"));
                r.setIdDemande(rs.getInt("id_demande"));
                r.setCompteRendu(rs.getString("compte_rendu_texte"));
                r.setFichierJoint(rs.getString("fichier_joint"));
                r.setDateResultat(rs.getTimestamp("date_resultat"));
                r.setEtat(rs.getString("etat"));
                try { r.setScoreGravite(rs.getInt("score_gravite")); } catch (SQLException ignored) {}
                try { r.setNiveauGravite(rs.getString("niveau_gravite")); } catch (SQLException ignored) {}
                try { r.setRecommandation(rs.getString("recommandation")); } catch (SQLException ignored) {}
                try {
                    String nom    = rs.getString("nom");
                    String prenom = rs.getString("prenom");
                    if (nom != null && prenom != null)
                        r.setNomPatient(nom + " " + prenom);
                } catch (SQLException ignored) {}
                list.add(r);
            }
            return list;
        } catch (SQLException e) {
            System.out.println("❌ afficher (avec JOIN) : " + e.getMessage());
        }
        // Fallback sans JOIN
        String sql2 = "SELECT * FROM resultats";
        try {
            Statement st = cnx.createStatement();
            ResultSet rs = st.executeQuery(sql2);
            while (rs.next()) {
                Resultats r = new Resultats();
                r.setIdResultat(rs.getInt("id_resultat"));
                r.setIdDemande(rs.getInt("id_demande"));
                r.setCompteRendu(rs.getString("compte_rendu_texte"));
                r.setFichierJoint(rs.getString("fichier_joint"));
                r.setDateResultat(rs.getTimestamp("date_resultat"));
                r.setEtat(rs.getString("etat"));
                try { r.setScoreGravite(rs.getInt("score_gravite")); } catch (SQLException ignored) {}
                try { r.setNiveauGravite(rs.getString("niveau_gravite")); } catch (SQLException ignored) {}
                try { r.setRecommandation(rs.getString("recommandation")); } catch (SQLException ignored) {}
                list.add(r);
            }
        } catch (SQLException e) {
            System.out.println("Erreur affichage (fallback) : " + e.getMessage());
        }
        return list;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // SELECT BY ID avec JOIN patient
    // ─────────────────────────────────────────────────────────────────────────
    public Resultats getById(int idResultat) {
        String sql = "SELECT r.*, p.nom, p.prenom " +
                "FROM resultats r " +
                "LEFT JOIN examens_demandes ed ON r.id_demande       = ed.id_demande " +
                "LEFT JOIN consultations    c  ON ed.id_consultation = c.id_consultation " +
                "LEFT JOIN admissions       a  ON c.id_admission     = a.id_admission " +
                "LEFT JOIN patients         p  ON a.id_patient       = p.id_patient " +
                "WHERE r.id_resultat=?";
        try {
            PreparedStatement ps = cnx.prepareStatement(sql);
            ps.setInt(1, idResultat);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                Resultats r = new Resultats();
                r.setIdResultat(rs.getInt("id_resultat"));
                r.setIdDemande(rs.getInt("id_demande"));
                r.setCompteRendu(rs.getString("compte_rendu_texte"));
                r.setFichierJoint(rs.getString("fichier_joint"));
                r.setDateResultat(rs.getTimestamp("date_resultat"));
                r.setEtat(rs.getString("etat"));
                try { r.setScoreGravite(rs.getInt("score_gravite")); } catch (SQLException ignored) {}
                try { r.setNiveauGravite(rs.getString("niveau_gravite")); } catch (SQLException ignored) {}
                try { r.setRecommandation(rs.getString("recommandation")); } catch (SQLException ignored) {}
                try {
                    String nom    = rs.getString("nom");
                    String prenom = rs.getString("prenom");
                    if (nom != null && prenom != null)
                        r.setNomPatient(nom + " " + prenom);
                } catch (SQLException ignored) {}
                return r;
            }
        } catch (SQLException e) {
            System.out.println("Erreur recherche : " + e.getMessage());
        }
        return null;
    }

    /** @deprecated Utiliser getDemandesAvecPatients() à la place */
    public java.util.List<Integer> getIdsDemandeDisponibles() {
        return new ArrayList<>(getDemandesAvecPatients().keySet());
    }
}
