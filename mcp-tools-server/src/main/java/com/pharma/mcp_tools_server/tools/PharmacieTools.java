package com.pharma.mcp_tools_server.tools;

import com.pharma.mcp_tools_server.entities.Medicament;
import com.pharma.mcp_tools_server.service.IServiceMedicament;
import com.pharma.mcp_tools_server.service.IServicePosologie;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
public class PharmacieTools {

    private final IServiceMedicament serviceMedicament;
    private final IServicePosologie servicePosologie;

    // Injection directe des services
    public PharmacieTools(IServiceMedicament serviceMedicament,
                          IServicePosologie servicePosologie) {
        this.serviceMedicament = serviceMedicament;
        this.servicePosologie = servicePosologie;
    }

    @McpTool(name = "rechercherMedicament",
            description = "Recherche des medicaments dans la base de la pharmacie par nom commercial ou par principe actif (dci), et/ou par indication (fievre, douleur, allergie, toux). Retourne nom, dci, forme, indication, contre-indications, prix et stock. Une liste vide signifie que le medicament n'existe pas dans la base.")
    public List<Medicament> rechercherMedicament(
            @McpToolParam(description = "Nom commercial ou principe actif, ex: paracetamol. Laisser vide si inconnu", required = false) String nom,
            @McpToolParam(description = "Indication ou symptome, ex: fievre. Laisser vide si inconnu", required = false) String indication) {
        return serviceMedicament.rechercher(nom, indication);
    }

    @McpTool(name = "verifierStock",
            description = "Verifie le stock d'un medicament a partir de son nom commercial exact. Si le stock est 0, propose des alternatives en stock avec le meme principe actif (dci).")
    public Map<String, Object> verifierStock(
            @McpToolParam(description = "Nom commercial exact du medicament, ex: Efferalgan 1000", required = true) String medicament) {

        Map<String, Object> resultat = new HashMap<>();
        List<Medicament> trouves = serviceMedicament.getByNom(medicament);

        if (trouves.isEmpty()) {
            resultat.put("trouve", false);
            resultat.put("message", "Information non disponible : medicament inconnu");
            return resultat;
        }
        Medicament m = trouves.get(0);
        resultat.put("trouve", true);
        resultat.put("nom", m.getNom());
        resultat.put("dci", m.getDci());
        resultat.put("stock", m.getStock());
        if (m.getStock() == 0) {
            resultat.put("alternatives", serviceMedicament.getAlternatives(m.getDci()));
        }
        return resultat;
    }

    @McpTool(name = "calculerPosologie",
            description = "Calcule la posologie recommandee (dose en mg, frequence, dose maximale par jour) a partir du fichier de posologies, selon le principe actif (dci), l'age en annees et le poids en kg. Obligatoire pour toute question de dose. Une liste vide signifie information non disponible : ne jamais inventer de dose.")
    public List<Map<String, Object>> calculerPosologie(
            @McpToolParam(description = "Principe actif (dci), ex: paracetamol", required = true) String dci,
            @McpToolParam(description = "Age du patient en annees", required = true) int age,
            @McpToolParam(description = "Poids du patient en kilogrammes", required = true) double poids) {
        return servicePosologie.calculer(dci, age, poids);
    }
}