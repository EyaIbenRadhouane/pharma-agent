package com.pharma.mcp_tools_server.service;

import com.pharma.mcp_tools_server.entities.Medicament;
import com.pharma.mcp_tools_server.entities.Patient;
import com.pharma.mcp_tools_server.entities.Prescription;
import com.pharma.mcp_tools_server.repository.MedicamentRepository;
import com.pharma.mcp_tools_server.repository.PatientRepository;
import com.pharma.mcp_tools_server.repository.PrescriptionRepository;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service // Spring cree un Bean de cette classe
@AllArgsConstructor // Lombok genere le constructeur => injection automatique
public class ServicePrescription implements IServicePrescription {

    private final PrescriptionRepository prescriptionRepository;
    private final PatientRepository patientRepository;
    private final MedicamentRepository medicamentRepository;

    @Override
    public Map<String, Object> enregistrer(String emailPatient, String nomMedicament,
                                           String posologie, int dureeJours) {
        Map<String, Object> resultat = new HashMap<>();

        // 1. Validation defensive des parametres
        if (dureeJours <= 0 || posologie == null || posologie.isBlank()) {
            resultat.put("succes", false);
            resultat.put("message", "Refuse : duree > 0 et posologie obligatoires");
            return resultat;
        }

        // 2. Le patient existe-t-il ?
        List<Patient> patients = patientRepository.findByEmailIgnoreCase(emailPatient.trim());
        if (patients.isEmpty()) {
            resultat.put("succes", false);
            resultat.put("message", "Refuse : patient introuvable avec cet e-mail");
            return resultat;
        }

        // 3. Le medicament existe-t-il ?
        List<Medicament> medicaments = medicamentRepository.findFirstByNomIgnoreCase(nomMedicament.trim());
        if (medicaments.isEmpty()) {
            resultat.put("succes", false);
            resultat.put("message", "Refuse : medicament introuvable");
            return resultat;
        }

        Patient patient = patients.get(0);
        Medicament medicament = medicaments.get(0);

        // 4. Allergie : on compare avec la dci (substance), pas avec la marque
        if (patient.getAllergies() != null && !patient.getAllergies().isBlank()) {
            String[] allergies = patient.getAllergies().split(",");
            for (String a : allergies) {
                if (a.trim().equalsIgnoreCase(medicament.getDci())) {
                    resultat.put("succes", false);
                    resultat.put("message", "Refuse : le patient est allergique a " + medicament.getDci());
                    return resultat;
                }
            }
        }

        // 5. Stock suffisant ?
        if (medicament.getStock() <= 0) {
            resultat.put("succes", false);
            resultat.put("message", "Refuse : stock epuise, proposer une alternative de meme dci");
            return resultat;
        }

        // 6. Enregistrement de la prescription
        Prescription prescription = Prescription.builder()
                .patient(patient)
                .medicament(medicament)
                .posologie(posologie)
                .dureeJours(dureeJours)
                .datePrescription(LocalDateTime.now())
                .emailEnvoye(false)
                .build();
        prescriptionRepository.save(prescription);

        // 7. On decremente le stock
        medicament.setStock(medicament.getStock() - 1);
        medicamentRepository.save(medicament);

        resultat.put("succes", true);
        resultat.put("prescriptionId", prescription.getId());
        resultat.put("patient", patient.getPrenom() + " " + patient.getNom());
        resultat.put("medicament", medicament.getNom());
        resultat.put("posologie", posologie);
        resultat.put("dureeJours", dureeJours);
        resultat.put("date", prescription.getDatePrescription().toString());
        return resultat;
    }
}