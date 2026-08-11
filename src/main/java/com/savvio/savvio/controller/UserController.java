package com.savvio.savvio.controller;

import com.savvio.savvio.dto.UpdatePasswordDTO;
import com.savvio.savvio.dto.UpdateUserDTO;
import com.savvio.savvio.dto.UserMeDTO;
import com.savvio.savvio.dto.UserNamesDTO;
import com.savvio.savvio.dto.MessageDTO;
import com.savvio.savvio.dto.DeleteAccountDTO;
import com.savvio.savvio.model.SavvioUser;
import com.savvio.savvio.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping("/me")
    public ResponseEntity<UserMeDTO> getCurrentUser(@AuthenticationPrincipal SavvioUser user) {
        return ResponseEntity.ok(userService.getCurrentUser(user));
    }

    @PutMapping("/name")
    public ResponseEntity<UserNamesDTO> updateName(
            @AuthenticationPrincipal SavvioUser user,
            @RequestBody UpdateUserDTO dto) {
        return ResponseEntity.ok(userService.updateUser(user, dto));
    }

    @PutMapping("/password")
    public ResponseEntity<MessageDTO> updatePassword(
            @AuthenticationPrincipal SavvioUser user,
            @RequestBody UpdatePasswordDTO dto) {
        return ResponseEntity.ok(userService.updatePassword(user, dto));
    }

    @DeleteMapping
    public ResponseEntity<MessageDTO> deleteAccount(
            @AuthenticationPrincipal SavvioUser user,
            @RequestBody DeleteAccountDTO dto) {
        return ResponseEntity.ok(userService.deleteAccount(user, dto));
    }

    @PutMapping("/ai-tutorial-watched")
    public ResponseEntity<MessageDTO> setAiTutorialWatched(@AuthenticationPrincipal SavvioUser user) {
        return ResponseEntity.ok(userService.setAiTutorialWatched(user));
    }
}
