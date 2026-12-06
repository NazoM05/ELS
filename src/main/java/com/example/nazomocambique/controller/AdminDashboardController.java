package com.example.nazomocambique.controller;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.example.nazomocambique.model.Pedido;
import com.example.nazomocambique.model.Produto;
import com.example.nazomocambique.model.StatusPedido;
import com.example.nazomocambique.repository.UsuarioRepository;
import com.example.nazomocambique.service.GestaoPedidoService;
import com.example.nazomocambique.service.ProdutoService;

@Controller
@PreAuthorize("hasRole('ADMIN')")
public class AdminDashboardController {

    private final GestaoPedidoService pedidosService;
    private final ProdutoService produtoService;
    private final UsuarioRepository usuarioRepository;

    public AdminDashboardController(GestaoPedidoService pedidosService, ProdutoService produtoService,
            UsuarioRepository usuarioRepository) {
        this.pedidosService = pedidosService;
        this.produtoService = produtoService;
        this.usuarioRepository = usuarioRepository;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.nazomocambique.service.CupomService cupomService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.nazomocambique.service.RelatorioVendasService relatorioVendas;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.nazomocambique.service.AvaliacaoService avaliacaoService;

    /** Tamanhos com até esta quantidade entram no alerta de estoque baixo. */
    static final int LIMITE_ESTOQUE_BAIXO = 2;

    /** Pedidos em CSV (Excel/Planilhas), com filtro opcional de período pela data do pedido. */
    @GetMapping("/admin/relatorios/pedidos.csv")
    public org.springframework.http.ResponseEntity<byte[]> pedidosCsv(
            @org.springframework.web.bind.annotation.RequestParam(required = false)
            @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate de,
            @org.springframework.web.bind.annotation.RequestParam(required = false)
            @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate ate) {
        String nome = "pedidos" + (de != null ? "-de-" + de : "") + (ate != null ? "-ate-" + ate : "") + ".csv";
        return org.springframework.http.ResponseEntity.ok()
                .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + nome + "\"")
                .header(org.springframework.http.HttpHeaders.CACHE_CONTROL, "no-store")
                .contentType(org.springframework.http.MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(relatorioVendas.pedidosCsv(de, ate));
    }

    @GetMapping("/admin/dashboard")
    public String dashboard(Model model) {
        List<Pedido> pedidos = pedidosService.listarTodos();
        var produtos = produtoService.listarTodos();

        long pedidosAbertos = pedidos.stream().filter(p -> p.getStatus() != null && p.getStatus().isEmAberto()).count();
        long pedidosPagos = pedidos.stream().filter(p -> p.getStatus() != null
                && p.getStatus() != StatusPedido.AGUARDANDO_PAGAMENTO
                && p.getStatus() != StatusPedido.CANCELADO).count();
        long produtosAtivos = produtos.stream().filter(Produto::isStatus).count();
        BigDecimal faturamento = pedidos.stream()
                .filter(p -> p.getStatus() != null && p.getStatus() != StatusPedido.AGUARDANDO_PAGAMENTO
                        && p.getStatus() != StatusPedido.CANCELADO)
                .map(Pedido::getTotal).filter(v -> v != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<Pedido> recentes = pedidos.stream()
                .sorted(Comparator.comparing(Pedido::getCriadoEm,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(6).toList();

        model.addAttribute("totalPedidos", pedidos.size());
        model.addAttribute("pedidosAbertos", pedidosAbertos);
        model.addAttribute("pedidosPagos", pedidosPagos);
        model.addAttribute("totalClientes", usuarioRepository.count());
        model.addAttribute("totalProdutos", produtos.size());
        model.addAttribute("produtosAtivos", produtosAtivos);
        model.addAttribute("faturamento", faturamento);
        model.addAttribute("pedidosRecentes", recentes);
        // Cupons e parcerias: só com a chave geral ligada em Configurações
        boolean cuponsLigados = cupomService != null && cupomService.ligado();
        model.addAttribute("cuponsLigados", cuponsLigados);
        if (cuponsLigados) {
            var relatorio = cupomService.relatorio(null, null);
            model.addAttribute("metricasCupons", relatorio);
            model.addAttribute("cuponsVendas", relatorio.stream().map(r -> r.vendas()).reduce(BigDecimal.ZERO, BigDecimal::add));
            model.addAttribute("cuponsUsos", relatorio.stream().mapToLong(r -> r.usos()).sum());
            model.addAttribute("cuponsDesconto", relatorio.stream().map(r -> r.descontoConcedido()).reduce(BigDecimal.ZERO, BigDecimal::add));
        }
        // Conciliação: estornos que ainda não foram confirmados pelo Asaas (ou que falharam e exigem ação manual)
        model.addAttribute("estornosPendentes", pedidos.stream()
                .filter(p -> p.getEstornoStatus() != null && !"CONFIRMADO".equals(p.getEstornoStatus())).toList());
        model.addAttribute("avaliacoesPendentes", avaliacaoService == null ? 0L : avaliacaoService.totalPendentes());
        // Alerta de estoque: tamanhos esgotados ou quase (produtos ativos)
        var baixo = produtoService.estoqueBaixo(LIMITE_ESTOQUE_BAIXO);
        model.addAttribute("estoqueBaixo", baixo.stream().limit(12).toList());
        model.addAttribute("estoqueBaixoTotal", baixo.size());
        model.addAttribute("limiteEstoqueBaixo", LIMITE_ESTOQUE_BAIXO);
        return "admin/dashboard";
    }
}
