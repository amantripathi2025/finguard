package dev.finguard.ledger;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

        @RestController
        @RequestMapping("/api/v1/transfers")
        public class TransferController {

            private final LedgerService ledger;

            public TransferController(LedgerService ledger) {
                this.ledger = ledger;
            }

            @PostMapping
            @ResponseStatus(HttpStatus.CREATED)
            public UUID transfer(@Valid @RequestBody TransferRequest req,
                                 @RequestHeader("Idempotency-Key") String idempotencyKey,
                                 Authentication auth) {
                return ledger.transfer(req, UUID.fromString(auth.getName()), idempotencyKey);
            }
        }



