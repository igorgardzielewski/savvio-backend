package com.savvio.savvio.controller;

import com.savvio.savvio.dto.*;
import com.savvio.savvio.model.SavvioUser;
import com.savvio.savvio.service.FamilyService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/family")
@RequiredArgsConstructor
public class FamilyController {

    private final FamilyService familyService;

    @PostMapping
    public ResponseEntity<FamilyResponseDTO> createFamily(
            @AuthenticationPrincipal SavvioUser user,
            @RequestBody CreateFamilyDTO dto) {
        return ResponseEntity.ok(familyService.createFamily(user, dto));
    }

    @GetMapping
    public ResponseEntity<FamilyResponseDTO> getFamily(@AuthenticationPrincipal SavvioUser user) {
        return ResponseEntity.ok(familyService.getFamily(user));
    }

    @PostMapping("/generate-code")
    public ResponseEntity<InviteCodeResponseDTO> generateInviteCode(@AuthenticationPrincipal SavvioUser user) {
        return ResponseEntity.ok(familyService.generateNewInviteCode(user));
    }

    @PostMapping("/join")
    public ResponseEntity<FamilyResponseDTO> joinFamily(
            @AuthenticationPrincipal SavvioUser user,
            @RequestBody JoinFamilyDTO dto) {
        return ResponseEntity.ok(familyService.joinFamily(user, dto));
    }

    @DeleteMapping("/members/{userId}")
    public ResponseEntity<MessageDTO> removeMember(
            @AuthenticationPrincipal SavvioUser user,
            @PathVariable Long userId) {
        return ResponseEntity.ok(familyService.removeMember(user, userId));
    }

    @PutMapping("/share-level")
    public ResponseEntity<FamilyMemberDTO> updateShareLevel(
            @AuthenticationPrincipal SavvioUser user,
            @RequestBody UpdateShareLevelDTO dto) {
        return ResponseEntity.ok(familyService.updateShareLevel(user, dto.getShareLevel()));
    }
}
