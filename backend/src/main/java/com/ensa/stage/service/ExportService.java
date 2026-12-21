package com.ensa.stage.service;

import com.ensa.stage.exception.BusinessException;
import com.ensa.stage.model.Convention;
import com.ensa.stage.model.Etudiant;
import com.ensa.stage.model.Soutenance;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Service
public class ExportService {

    public byte[] exportEtudiantsSansStageCsv(List<Etudiant> list) {
        StringBuilder sb = new StringBuilder("Numero;Nom;Prenom;Email;Filiere;Annee\n");
        for (Etudiant e : list) {
            sb.append(e.getNumeroEtudiant()).append(';')
              .append(e.getNom()).append(';')
              .append(e.getPrenom()).append(';')
              .append(e.getEmail()).append(';')
              .append(e.getFiliere().getCode()).append(';')
              .append(e.getAnneeEtude()).append('\n');
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    public byte[] exportConventionsExcel(List<Convention> list) {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("Conventions");
            Row header = sheet.createRow(0);
            String[] cols = {"Numéro", "Étudiant", "Filière", "Entreprise", "Encadrant", "Début", "Fin", "Statut"};
            for (int i = 0; i < cols.length; i++) header.createCell(i).setCellValue(cols[i]);

            int r = 1;
            for (Convention c : list) {
                Row row = sheet.createRow(r++);
                row.createCell(0).setCellValue(c.getNumeroUnique() != null ? c.getNumeroUnique() : "-");
                row.createCell(1).setCellValue(c.getEtudiant().getPrenom() + " " + c.getEtudiant().getNom());
                row.createCell(2).setCellValue(c.getEtudiant().getFiliere().getCode());
                row.createCell(3).setCellValue(c.getEntreprise().getRaisonSociale());
                row.createCell(4).setCellValue(c.getEncadrant() != null ? c.getEncadrant().getPrenom() + " " + c.getEncadrant().getNom() : "Non affecté");
                row.createCell(5).setCellValue(c.getDateDebut().toString());
                row.createCell(6).setCellValue(c.getDateFin().toString());
                row.createCell(7).setCellValue(c.getStatut().name());
            }
            wb.write(baos);
            return baos.toByteArray();
        } catch (Exception e) {
            throw new BusinessException("Erreur export Excel conventions : " + e.getMessage());
        }
    }

    public byte[] exportSoutenancesExcel(List<Soutenance> list) {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("Soutenances");
            Row header = sheet.createRow(0);
            String[] cols = {"Date", "Heure", "Salle", "Étudiant", "Sujet", "Note Finale", "Mention"};
            for (int i = 0; i < cols.length; i++) header.createCell(i).setCellValue(cols[i]);

            int r = 1;
            for (Soutenance s : list) {
                Row row = sheet.createRow(r++);
                row.createCell(0).setCellValue(s.getDateSoutenance().toString());
                row.createCell(1).setCellValue(s.getHeureDebut().toString());
                row.createCell(2).setCellValue(s.getSalle().getNom());
                row.createCell(3).setCellValue(s.getConvention().getEtudiant().getPrenom() + " " + s.getConvention().getEtudiant().getNom());
                row.createCell(4).setCellValue(s.getConvention().getSujet());
                if (s.getNoteFinale() != null) {
                    row.createCell(5).setCellValue(s.getNoteFinale());
                    row.createCell(6).setCellValue(s.getMention() != null ? s.getMention() : "-");
                } else {
                    long nbNotesJury = s.getJury() != null
                            ? s.getJury().stream().filter(j -> j.getNote() != null).count()
                            : 0;
                    String pendingLabel = nbNotesJury < 3
                            ? "Notes du jury incomplètes (" + nbNotesJury + "/3)"
                            : "En attente (éval. tuteur)";
                    row.createCell(5).setCellValue(pendingLabel);
                    row.createCell(6).setCellValue(pendingLabel);
                }
            }
            wb.write(baos);
            return baos.toByteArray();
        } catch (Exception e) {
            throw new BusinessException("Erreur export Excel soutenances : " + e.getMessage());
        }
    }
}
