package com.ensa.stage.service;

import com.ensa.stage.exception.BusinessException;
import com.ensa.stage.exception.ResourceNotFoundException;
import com.ensa.stage.model.*;
import com.ensa.stage.model.enums.Role;
import com.ensa.stage.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class MessageService {

    private static final int MAX_CONTENT_LENGTH = 4000;

    private final MessageRepository messageRepository;
    private final CompteRepository compteRepository;
    private final ConventionRepository conventionRepository;
    private final CandidatureRepository candidatureRepository;
    private final CoordinateurRepository coordinateurRepository;
    private final EtudiantRepository etudiantRepository;
    private final NotificationService notificationService;
    private final FileStorageService fileStorageService;

    public record ConversationView(
            Long correspondantId,
            String nomComplet,
            String role,
            String relation,
            String email,
            String dernierMessage,
            LocalDateTime dateDernierMessage,
            long nonLus
    ) {}

    public record MessageView(
            Long id,
            Long expediteurId,
            String expediteurNom,
            String expediteurRole,
            Long destinataireId,
            String contenu,
            boolean pieceJointeDisponible,
            String pieceJointeNom,
            String pieceJointeType,
            Long pieceJointeTaille,
            boolean lu,
            LocalDateTime dateEnvoi
    ) {}

    public record AttachmentDownload(byte[] bytes, String filename, String contentType) {}

    @Transactional(readOnly = true)
    public List<ConversationView> listConversations(Compte currentUser) {
        Map<Long, String> relations = resolveAuthorizedContacts(currentUser);
        if (relations.isEmpty()) {
            return List.of();
        }

        List<Message> userMessages = messageRepository.findAllForUser(currentUser.getId());
        Map<Long, Message> lastMessageByPeer = new HashMap<>();
        Map<Long, Long> unreadByPeer = new HashMap<>();

        for (Message m : userMessages) {
            Long peerId = m.getExpediteur().getId().equals(currentUser.getId())
                    ? m.getDestinataire().getId()
                    : m.getExpediteur().getId();
            if (!relations.containsKey(peerId)) {
                continue;
            }
            lastMessageByPeer.putIfAbsent(peerId, m);
            if (m.getDestinataire().getId().equals(currentUser.getId()) && !m.isLu()) {
                unreadByPeer.merge(peerId, 1L, Long::sum);
            }
        }

        List<Compte> peers = compteRepository.findAllById(relations.keySet());
        List<ConversationView> result = new ArrayList<>();
        for (Compte peer : peers) {
            Message last = lastMessageByPeer.get(peer.getId());
            String lastText = last == null ? null : (last.getContenu().isBlank() && last.getPieceJointeNom() != null
                    ? last.getPieceJointeNom()
                    : last.getContenu());
            result.add(new ConversationView(
                    peer.getId(),
                    displayName(peer),
                    peer.getRole().name(),
                    relations.get(peer.getId()),
                    peer.getEmail(),
                    lastText,
                    last != null ? last.getDateEnvoi() : null,
                    unreadByPeer.getOrDefault(peer.getId(), 0L)
            ));
        }

        result.sort(Comparator
                .comparing(ConversationView::dateDernierMessage, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(ConversationView::nomComplet, String.CASE_INSENSITIVE_ORDER));
        return result;
    }

    @Transactional(readOnly = true)
    public List<MessageView> getConversation(Compte currentUser, Long peerId) {
        Compte peer = getAuthorizedPeer(currentUser, peerId);
        return messageRepository.findConversation(currentUser.getId(), peer.getId())
                .stream()
                .map(this::toView)
                .toList();
    }

    @Transactional
    public MessageView sendMessage(Compte currentUser, Long peerId, String rawContent, MultipartFile file) {
        Compte peer = getAuthorizedPeer(currentUser, peerId);
        String content = rawContent == null ? "" : rawContent.trim();
        boolean hasFile = file != null && !file.isEmpty();

        if (content.isEmpty() && !hasFile) {
            throw new BusinessException("Le message ne peut pas être vide.");
        }
        if (content.length() > MAX_CONTENT_LENGTH) {
            throw new BusinessException("Le message ne peut pas dépasser " + MAX_CONTENT_LENGTH + " caractères.");
        }

        FileStorageService.StoredAttachment stored = null;
        if (hasFile) {
            stored = fileStorageService.storeMessageAttachment(file);
        }

        Message saved;
        try {
            Message message = Message.builder()
                    .expediteur(currentUser)
                    .destinataire(peer)
                    .contenu(content)
                    .pieceJointePath(stored != null ? stored.relativePath() : null)
                    .pieceJointeNom(stored != null ? stored.safeOriginalName() : null)
                    .pieceJointeType(stored != null ? stored.contentType() : null)
                    .pieceJointeTaille(stored != null ? stored.size() : null)
                    .lu(false)
                    .build();
            saved = messageRepository.save(message);
        } catch (RuntimeException e) {
            if (stored != null) {
                fileStorageService.deleteQuietly(stored.relativePath());
            }
            throw e;
        }

        String preview = content.isEmpty() && stored != null
                ? stored.safeOriginalName()
                : (content.length() > 100 ? content.substring(0, 100) + "..." : content);
        notificationService.notifier(
                peer,
                "Nouveau message de " + displayName(currentUser),
                preview
        );

        return toView(saved);
    }

    @Transactional
    public void markConversationRead(Compte currentUser, Long peerId) {
        getAuthorizedPeer(currentUser, peerId);
        messageRepository.markConversationRead(peerId, currentUser.getId());
    }

    @Transactional(readOnly = true)
    public long countUnread(Compte currentUser) {
        return messageRepository.countNonLus(currentUser.getId());
    }

    @Transactional(readOnly = true)
    public AttachmentDownload downloadAttachment(Compte currentUser, Long messageId) {
        Message message = messageRepository.findById(messageId)
                .orElseThrow(() -> new ResourceNotFoundException("Message introuvable."));
        boolean isParticipant = message.getExpediteur().getId().equals(currentUser.getId())
                || message.getDestinataire().getId().equals(currentUser.getId());
        if (!isParticipant) {
            throw new AccessDeniedException("Accès refusé à cette pièce jointe.");
        }
        Long otherId = message.getExpediteur().getId().equals(currentUser.getId())
                ? message.getDestinataire().getId()
                : message.getExpediteur().getId();
        getAuthorizedPeer(currentUser, otherId);

        if (message.getPieceJointePath() == null || message.getPieceJointePath().isBlank()) {
            throw new ResourceNotFoundException("Aucune pièce jointe pour ce message.");
        }
        byte[] bytes = fileStorageService.loadBytes(message.getPieceJointePath());
        String filename = message.getPieceJointeNom() == null ? "piece-jointe" : message.getPieceJointeNom();
        String contentType = message.getPieceJointeType() == null ? "application/octet-stream" : message.getPieceJointeType();
        return new AttachmentDownload(bytes, filename, contentType);
    }

    private Compte getAuthorizedPeer(Compte currentUser, Long peerId) {
        if (peerId == null || peerId.equals(currentUser.getId())) {
            throw new AccessDeniedException("Destinataire non autorisé.");
        }
        Map<Long, String> authorized = resolveAuthorizedContacts(currentUser);
        if (!authorized.containsKey(peerId)) {
            throw new AccessDeniedException("Vous n'êtes pas autorisé à échanger avec cet utilisateur.");
        }
        return compteRepository.findById(peerId)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable."));
    }

    /**
     * Strict relationship-based authorization (no arbitrary messaging):
     * - Student <-> assigned supervising teacher (via Convention.encadrant)
     * - Student <-> associated company (via Convention or Candidature)
     * - Student <-> department coordinator (same Filiere)
     */
    private Map<Long, String> resolveAuthorizedContacts(Compte user) {
        Map<Long, String> contacts = new LinkedHashMap<>();
        Role role = user.getRole();

        if (role == Role.ETUDIANT && user instanceof Etudiant etu) {
            for (Convention c : conventionRepository.findByEtudiantId(etu.getId())) {
                if (c.getEncadrant() != null) {
                    contacts.putIfAbsent(c.getEncadrant().getId(), "ENCADRANT");
                }
                if (c.getEntreprise() != null) {
                    contacts.putIfAbsent(c.getEntreprise().getId(), "ENTREPRISE");
                }
            }
            for (Candidature cand : candidatureRepository.findByEtudiantIdOrderByDateCandidatureDesc(etu.getId())) {
                if (cand.getOffre() != null && cand.getOffre().getEntreprise() != null) {
                    contacts.putIfAbsent(cand.getOffre().getEntreprise().getId(), "ENTREPRISE");
                }
            }
            if (etu.getFiliere() != null) {
                for (Coordinateur coord : coordinateurRepository.findByFiliereId(etu.getFiliere().getId())) {
                    contacts.putIfAbsent(coord.getId(), "COORDINATEUR");
                }
            }
        } else if (role == Role.ENSEIGNANT) {
            for (Convention c : conventionRepository.findByEncadrantId(user.getId())) {
                if (c.getEtudiant() != null) {
                    contacts.putIfAbsent(c.getEtudiant().getId(), "ETUDIANT");
                }
            }
        } else if (role == Role.ENTREPRISE) {
            for (Convention c : conventionRepository.findByEntrepriseId(user.getId())) {
                if (c.getEtudiant() != null) {
                    contacts.putIfAbsent(c.getEtudiant().getId(), "ETUDIANT");
                }
            }
            for (Candidature cand : candidatureRepository.findByOffreEntrepriseIdOrderByDateCandidatureDesc(user.getId())) {
                if (cand.getEtudiant() != null) {
                    contacts.putIfAbsent(cand.getEtudiant().getId(), "ETUDIANT");
                }
            }
        } else if (role == Role.COORDINATEUR && user instanceof Coordinateur coord && coord.getFiliere() != null) {
            for (Etudiant etu : etudiantRepository.findByFiliereId(coord.getFiliere().getId())) {
                contacts.putIfAbsent(etu.getId(), "ETUDIANT");
            }
        }

        contacts.remove(user.getId());
        return contacts;
    }

    private MessageView toView(Message m) {
        return new MessageView(
                m.getId(),
                m.getExpediteur().getId(),
                displayName(m.getExpediteur()),
                m.getExpediteur().getRole().name(),
                m.getDestinataire().getId(),
                m.getContenu(),
                m.getPieceJointePath() != null && !m.getPieceJointePath().isBlank(),
                m.getPieceJointeNom(),
                m.getPieceJointeType(),
                m.getPieceJointeTaille(),
                m.isLu(),
                m.getDateEnvoi()
        );
    }

    private String displayName(Compte c) {
        if (c instanceof Entreprise e && e.getRaisonSociale() != null && !e.getRaisonSociale().isBlank()) {
            return e.getRaisonSociale();
        }
        String full = ((c.getPrenom() == null ? "" : c.getPrenom()) + " " + (c.getNom() == null ? "" : c.getNom())).trim();
        return full.isEmpty() ? c.getEmail() : full;
    }
}
