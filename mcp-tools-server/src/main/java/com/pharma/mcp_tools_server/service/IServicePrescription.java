package com.pharma.mcp_tools_server.service;

import java.util.Map;

public interface IServicePrescription {
    Map<String, Object> enregistrer(String emailPatient, String nomMedicament,
                                    String posologie, int dureeJours);
}