package com.savvio.savvio.controller;

import com.savvio.savvio.dto.EmailTransactionDTO;
import com.savvio.savvio.model.SavvioUser;
import com.savvio.savvio.service.GmailMailReader;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/gmail")
@RequiredArgsConstructor
public class GmailController {

}

