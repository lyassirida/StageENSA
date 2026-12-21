package com.ensa.stage.service;

import com.ensa.stage.exception.BusinessException;
import com.ensa.stage.model.Convention;
import com.ensa.stage.model.JuryMembre;
import com.ensa.stage.model.Soutenance;
import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.FileOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

@Slf4j
@Service
public class PdfGeneratorService {

    @Value("${app.storage.upload-dir:./uploads}")
    private String uploadDir;

    public String genererConventionPdf(Convention conv) {
        try {
            Path dir = Paths.get(uploadDir, "conventions").toAbsolutePath().normalize();
            Files.createDirectories(dir);
            String filename = conv.getNumeroUnique() + ".pdf";
            Path out = dir.resolve(filename);

            Document doc = new Document(PageSize.A4, 40, 40, 40, 40);
            PdfWriter.getInstance(doc, new FileOutputStream(out.toFile()));
            doc.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, new Color(15, 45, 95));
            Font subFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, Color.DARK_GRAY);
            Font bodyFont = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.BLACK);

            Paragraph header = new Paragraph("UNIVERSITÉ SULTAN MOULAY SLIMANE\nÉCOLE NATIONALE DES SCIENCES APPLIQUÉES DE KHOURIBGA", subFont);
            header.setAlignment(Element.ALIGN_CENTER);
            doc.add(header);
            doc.add(new Paragraph(" "));

            Paragraph title = new Paragraph("CONVENTION DE STAGE N° " + conv.getNumeroUnique(), titleFont);
            title.setAlignment(Element.ALIGN_CENTER);
            doc.add(title);
            doc.add(new Paragraph(" "));

            PdfPTable table = new PdfPTable(2);
            table.setWidthPercentage(100);
            addRow(table, "Année Universitaire", conv.getAnneeUniversitaire().getLibelle(), subFont, bodyFont);
            addRow(table, "Étudiant", conv.getEtudiant().getPrenom() + " " + conv.getEtudiant().getNom() + " (" + conv.getEtudiant().getNumeroEtudiant() + ")", subFont, bodyFont);
            addRow(table, "Filière", conv.getEtudiant().getFiliere().getCode() + " - " + conv.getEtudiant().getFiliere().getLibelle(), subFont, bodyFont);
            addRow(table, "Entreprise d'accueil", conv.getEntreprise().getRaisonSociale() + " (" + conv.getEntreprise().getVille() + ")", subFont, bodyFont);
            addRow(table, "Tuteur en entreprise", conv.getTuteurEntreprise() + " (" + conv.getTuteurEmail() + ")", subFont, bodyFont);
            addRow(table, "Encadrant pédagogique", conv.getEncadrant() != null ? conv.getEncadrant().getPrenom() + " " + conv.getEncadrant().getNom() : "À affecter", subFont, bodyFont);
            addRow(table, "Période du stage", "Du " + conv.getDateDebut() + " au " + conv.getDateFin(), subFont, bodyFont);
            addRow(table, "Sujet", conv.getSujet(), subFont, bodyFont);
            addRow(table, "Missions", conv.getMissions(), subFont, bodyFont);
            addRow(table, "Gratification", conv.isGratificationPrevue() ? conv.getMontantGratification() + " MAD / mois" : "Non prévue", subFont, bodyFont);
            doc.add(table);

            doc.add(new Paragraph("\n\n"));
            Paragraph signatures = new Paragraph(
                    "Fait à Khouribga, le " + java.time.LocalDate.now() + "\n\n" +
                    "L'Étudiant(e)                    L'Entreprise                    Le Directeur / Coordinateur",
                    bodyFont);
            signatures.setAlignment(Element.ALIGN_CENTER);
            doc.add(signatures);

            doc.close();
            return "conventions/" + filename;
        } catch (Exception e) {
            log.error("Erreur lors de la génération du PDF de convention {}", conv != null ? conv.getId() : null, e);
            throw new BusinessException("Erreur lors de la génération du PDF de la convention.");
        }
    }

    public byte[] genererProcesVerbalBytes(Soutenance s) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 40, 40, 40, 40);
            PdfWriter.getInstance(doc, baos);
            doc.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 15, new Color(15, 45, 95));
            Font subFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.DARK_GRAY);
            Font bodyFont = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.BLACK);

            Paragraph title = new Paragraph("PROCÈS-VERBAL DE SOUTENANCE PFE", titleFont);
            title.setAlignment(Element.ALIGN_CENTER);
            doc.add(title);
            doc.add(new Paragraph(" "));

            Convention conv = s.getConvention();
            PdfPTable table = new PdfPTable(2);
            table.setWidthPercentage(100);
            addRow(table, "Étudiant", conv.getEtudiant().getPrenom() + " " + conv.getEtudiant().getNom(), subFont, bodyFont);
            addRow(table, "Filière", conv.getEtudiant().getFiliere().getLibelle(), subFont, bodyFont);
            addRow(table, "Sujet PFE", conv.getSujet(), subFont, bodyFont);
            addRow(table, "Date & Salle", s.getDateSoutenance() + " à " + s.getHeureDebut() + " - Salle " + s.getSalle().getNom(), subFont, bodyFont);
            long nbNotesJury = s.getJury() != null
                    ? s.getJury().stream().filter(j -> j.getNote() != null).count()
                    : 0;
            String noteText;
            String decision;
            if (s.getNoteFinale() != null) {
                noteText = String.format("%.2f / 20", s.getNoteFinale());
                decision = (Boolean.TRUE.equals(s.getAdmis()) ? "ADMIS" : "AJOURNÉ")
                        + " — " + (s.getMention() != null ? s.getMention() : "-");
            } else if (nbNotesJury < 3) {
                noteText = "Notes du jury incomplètes (" + nbNotesJury + "/3)";
                decision = "Notes du jury incomplètes (" + nbNotesJury + "/3)";
            } else {
                noteText = "En attente de l'évaluation du tuteur entreprise";
                decision = "En attente de l'évaluation du tuteur entreprise";
            }
            addRow(table, "Note Finale", noteText, subFont, bodyFont);
            addRow(table, "Décision & Mention", decision, subFont, bodyFont);
            doc.add(table);

            doc.add(new Paragraph("\nMembres du Jury :", subFont));
            for (JuryMembre jm : s.getJury()) {
                doc.add(new Paragraph("- " + jm.getEnseignant().getPrenom() + " " + jm.getEnseignant().getNom()
                        + " (" + jm.getRoleJury() + ") : " + (jm.getNote() != null ? jm.getNote() + "/20" : "-"), bodyFont));
            }

            doc.close();
            return baos.toByteArray();
        } catch (Exception e) {
            log.error("Erreur lors de la génération du PV de soutenance {}", s != null ? s.getId() : null, e);
            throw new BusinessException("Erreur lors de la génération du procès-verbal.");
        }
    }

    private void addRow(PdfPTable table, String label, String value, Font labelFont, Font valFont) {
        PdfPCell c1 = new PdfPCell(new Phrase(label, labelFont));
        c1.setBackgroundColor(new Color(240, 244, 250));
        c1.setPadding(6);
        PdfPCell c2 = new PdfPCell(new Phrase(value != null ? value : "-", valFont));
        c2.setPadding(6);
        table.addCell(c1);
        table.addCell(c2);
    }
}
