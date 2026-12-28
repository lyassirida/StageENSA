package com.ensa.stage.controller;

import com.ensa.stage.model.Compte;
import com.ensa.stage.service.MessageService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/messages")
@RequiredArgsConstructor
public class MessageController {

    private final MessageService messageService;
    private final CurrentUserHelper currentUserHelper;

    @GetMapping("/conversations")
    public ResponseEntity<List<MessageService.ConversationView>> conversations(Authentication auth) {
        Compte user = currentUserHelper.getCompte(auth);
        return ResponseEntity.ok(messageService.listConversations(user));
    }

    @GetMapping("/avec/{correspondantId}")
    public ResponseEntity<List<MessageService.MessageView>> getConversation(
            @PathVariable Long correspondantId,
            Authentication auth) {
        Compte user = currentUserHelper.getCompte(auth);
        return ResponseEntity.ok(messageService.getConversation(user, correspondantId));
    }

    @PostMapping(value = "/avec/{correspondantId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<MessageService.MessageView> sendMessage(
            @PathVariable Long correspondantId,
            @RequestParam(value = "contenu", required = false, defaultValue = "") String contenu,
            @RequestParam(value = "file", required = false) MultipartFile file,
            Authentication auth) {
        Compte user = currentUserHelper.getCompte(auth);
        return ResponseEntity.ok(messageService.sendMessage(user, correspondantId, contenu, file));
    }

    @PostMapping("/avec/{correspondantId}/lire")
    public ResponseEntity<?> markRead(@PathVariable Long correspondantId, Authentication auth) {
        Compte user = currentUserHelper.getCompte(auth);
        messageService.markConversationRead(user, correspondantId);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/non-lus")
    public ResponseEntity<Map<String, Long>> unreadCount(Authentication auth) {
        Compte user = currentUserHelper.getCompte(auth);
        return ResponseEntity.ok(Map.of("count", messageService.countUnread(user)));
    }

    @GetMapping("/{messageId}/piece-jointe")
    public ResponseEntity<byte[]> downloadAttachment(@PathVariable Long messageId, Authentication auth) {
        Compte user = currentUserHelper.getCompte(auth);
        MessageService.AttachmentDownload dl = messageService.downloadAttachment(user, messageId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + dl.filename().replace("\"", "") + "\"")
                .contentType(MediaType.parseMediaType(dl.contentType()))
                .body(dl.bytes());
    }
}
