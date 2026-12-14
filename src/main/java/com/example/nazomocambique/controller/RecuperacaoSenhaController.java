package com.example.nazomocambique.controller;


import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.nazomocambique.service.RedefinicaoSenhaService;

@Controller
public class RecuperacaoSenhaController {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(RecuperacaoSenhaController.class);

    private final RedefinicaoSenhaService service;

    public RecuperacaoSenhaController(RedefinicaoSenhaService service) {
        this.service = service;
    }

    @GetMapping("/esqueci-senha")
    public String esqueciSenha() {
        return "esqueci-senha";
    }

    @PostMapping("/esqueci-senha")
    public String solicitar(@RequestParam("email") String email, Model model, RedirectAttributes flash) {
        try {
            service.solicitar(email);
            // Vai direto para a tela do código (PRG: atualizar a página não reenvia o e-mail; o e-mail não fica na URL)
            flash.addFlashAttribute("email", email == null ? "" : email.trim());
            flash.addFlashAttribute("sucesso", "Se o e-mail estiver cadastrado e ativo, enviamos um código de 6 dígitos. Confira a caixa de entrada e o spam e digite-o abaixo.");
            return "redirect:/redefinir-senha";
        } catch (RuntimeException e) {
            // Sem isto o motivo (SMTP recusado, remetente não verificado, chave errada...) some e não dá para diagnosticar.
            LOG.warn("Falha ao enviar o código de recuperação de senha: {}", causas(e));
            model.addAttribute("email", email == null ? "" : email.trim());
            model.addAttribute("erro", "Não foi possível enviar o código agora. Tente novamente mais tarde.");
        }
        return "esqueci-senha";
    }


    @GetMapping("/redefinir-senha")
    public String redefinirForm(@RequestParam(name = "email", required = false) String email, Model model) {
        if (!model.containsAttribute("email")) { // vindo do "Enviar código", o e-mail já chega preenchido
            model.addAttribute("email", email == null ? "" : email.trim());
        }
        return "redefinir-senha";
    }


    @PostMapping("/redefinir-senha")
    public String redefinir(@RequestParam("email") String email,
            @RequestParam("codigo") String codigo,
            @RequestParam("novaSenha") String novaSenha,
            @RequestParam("confirmarSenha") String confirmarSenha,
            Model model) {
        boolean sucesso = service.redefinir(email, codigo, novaSenha, confirmarSenha);
        if (sucesso) {
            return "redirect:/login?senhaRedefinida=true";
        }
        model.addAttribute("email", email == null ? "" : email.trim());
        model.addAttribute("erro", "Código inválido, expirado, já utilizado ou dados de senha incorretos. Confira o código e os requisitos da senha. Depois de várias tentativas erradas, aguarde um pouco antes de tentar de novo ou de pedir outro código.");
        return "redefinir-senha";
    }

    private static String causas(Throwable e) {
        StringBuilder sb = new StringBuilder();
        for (Throwable t = e; t != null && sb.length() < 600; t = t.getCause()) {
            if (sb.length() > 0) sb.append(" <- ");
            sb.append(t.getClass().getSimpleName()).append(": ").append(t.getMessage());
        }
        return sb.toString();
    }
}
