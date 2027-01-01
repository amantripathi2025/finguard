package dev.finguard.user;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class DeleteAccountController {

    private final UserDeletionService deletion;

    public DeleteAccountController(UserDeletionService deletion) {
        this.deletion = deletion;
    }

    /** Apna account permanently delete karo — wallets, postings, keys sab */
    @DeleteMapping("/me")
    public void deleteMe(Authentication auth) {
        deletion.deleteUser(UUID.fromString(auth.getName()));
    }
}
