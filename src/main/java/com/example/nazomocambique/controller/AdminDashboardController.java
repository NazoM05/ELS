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
        return "admin/dashboard";
    }
}
