package com.example.nazomocambique.controller;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.example.nazomocambique.model.StatusPedido;
import com.example.nazomocambique.repository.PedidoRepository;
import com.example.nazomocambique.repository.ProdutoRepository;
import com.example.nazomocambique.repository.UsuarioRepository;
import com.example.nazomocambique.service.ProdutoService;

@Controller
@PreAuthorize("hasRole('ADMIN')")
public class AdminDashboardController {

    // Pedidos que ainda não contam como venda
    private static final List<StatusPedido> NAO_PAGOS = List.of(StatusPedido.AGUARDANDO_PAGAMENTO, StatusPedido.CANCELADO);
    private static final List<StatusPedido> EM_ABERTO = java.util.Arrays.stream(StatusPedido.values())
            .filter(StatusPedido::isEmAberto).toList();

    private final PedidoRepository pedidoRepository;
    private final ProdutoRepository produtoRepository;
    private final ProdutoService produtoService;
    private final UsuarioRepository usuarioRepository;

    public AdminDashboardController(PedidoRepository pedidoRepository, ProdutoRepository produtoRepository,
            ProdutoService produtoService, UsuarioRepository usuarioRepository) {
        this.pedidoRepository = pedidoRepository;
        this.produtoRepository = produtoRepository;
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

    /** "/admin" sozinho caía na página de erro: leva ao painel. */
    @GetMapping({"/admin", "/admin/"})
    public String raiz() {
        return "redirect:/admin/dashboard";
    }

    @GetMapping("/admin/dashboard")
    public String dashboard(Model model) {
        // Tudo contado no banco: a tela não carrega mais o histórico inteiro de pedidos
        model.addAttribute("totalPedidos", pedidoRepository.count());
        model.addAttribute("pedidosAbertos", pedidoRepository.countByStatusIn(EM_ABERTO));
        model.addAttribute("pedidosPagos", pedidoRepository.countByStatusNotIn(NAO_PAGOS));
        model.addAttribute("totalClientes", usuarioRepository.count());
        model.addAttribute("totalProdutos", produtoRepository.count());
        model.addAttribute("produtosAtivos", produtoRepository.countByStatusTrue());
        model.addAttribute("faturamento", pedidoRepository.somarTotalExceto(NAO_PAGOS));
        model.addAttribute("pedidosRecentes", pedidoRepository.findTop6ByOrderByCriadoEmDescIdDesc());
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
        model.addAttribute("estornosPendentes",
                pedidoRepository.findAllByEstornoStatusIsNotNullAndEstornoStatusNotOrderByCriadoEmDescIdDesc("CONFIRMADO"));
        model.addAttribute("avaliacoesPendentes", avaliacaoService == null ? 0L : avaliacaoService.totalPendentes());
        // Alerta de estoque: tamanhos esgotados ou quase (produtos ativos)
        var baixo = produtoService.estoqueBaixo(LIMITE_ESTOQUE_BAIXO);
        model.addAttribute("estoqueBaixo", baixo.stream().limit(12).toList());
        model.addAttribute("estoqueBaixoTotal", baixo.size());
        model.addAttribute("limiteEstoqueBaixo", LIMITE_ESTOQUE_BAIXO);
        return "admin/dashboard";
    }
}
