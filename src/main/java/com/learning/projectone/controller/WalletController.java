package com.learning.projectone.controller;

import com.learning.projectone.dto.response.WalletLookupResponse;
import com.learning.projectone.dto.response.WalletResponse;
import com.learning.projectone.security.UserPrincipal;
import com.learning.projectone.service.WalletService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/wallets")
public class WalletController {

    private final WalletService walletService;

    public WalletController(WalletService walletService) {
        this.walletService = walletService;
    }

    @GetMapping
    public ResponseEntity<List<WalletResponse>> getMyWallets(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(walletService.getUserWallets(principal.getId()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<WalletResponse> getWalletById(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id) {
        boolean isAdmin = principal.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        return ResponseEntity.ok(walletService.getWalletById(principal.getId(), id, isAdmin));
    }

    @GetMapping("/lookup")
    public ResponseEntity<WalletLookupResponse> lookupRecipient(@RequestParam String email) {
        return ResponseEntity.ok(walletService.lookupRecipientByEmail(email));
    }
}

