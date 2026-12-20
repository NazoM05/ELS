package com.example.nazomocambique.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.example.nazomocambique.model.FreteConfig;
import com.example.nazomocambique.model.OpcaoFrete;
import com.example.nazomocambique.model.Pacote;
import com.example.nazomocambique.model.PlanoLoja;

/**
 * Monta as opções de entrega do pedido.
 *
 * - Melhor Envio ligado em Configurações (e token presente): uma opção por serviço das transportadoras ligadas
 *   (Correios, Jadlog, Azul...), com o acréscimo e os dias extras da loja.
 * - Melhor Envio desligado, sem token, sem CEP de origem ou fora do ar: uma opção "Entrega padrão" com a regra da loja
 *   (frete fixo + prazo por estado), então o checkout nunca fica sem frete.
 * - Frete grátis (R$ 99 no Sul, R$ 250 nas demais regiões) vale para a opção mais barata.
 * - "Retirar na loja" (ligado em Configurações) entra por último, sem custo, para não virar a escolha padrão.
 */
@Service
public class FreteService {

	public static final String CODIGO_PADRAO = "PADRAO";
	public static final String PREFIXO_MELHOR_ENVIO = "ME-";
	public static final String CODIGO_RETIRADA = "RETIRADA";
	public static final String CODIGO_UBER_FLASH = "UBER_FLASH";

	private static final Logger log = LoggerFactory.getLogger(FreteService.class);

	private final PrazoEntregaService prazos;
	private final FreteConfigService config;
	private final CotacaoMelhorEnvio melhorEnvio;
	private final PlanoLoja planoPadrao;

	public FreteService(PrazoEntregaService prazos, FreteConfigService config, CotacaoMelhorEnvio melhorEnvio) {
		this(prazos, config, melhorEnvio, PlanoLoja.COMPLETO);
	}

	@Autowired
	public FreteService(PrazoEntregaService prazos, FreteConfigService config, CotacaoMelhorEnvio melhorEnvio,
			@Value("${loja.plano:completo}") String plano) {
		this(prazos, config, melhorEnvio, PlanoLoja.de(plano));
	}

	FreteService(PrazoEntregaService prazos, FreteConfigService config, CotacaoMelhorEnvio melhorEnvio, PlanoLoja plano) {
		this.prazos = prazos;
		this.config = config;
		this.melhorEnvio = melhorEnvio;
		this.planoPadrao = plano;
	}

	/** Plano escolhido em Configurações; sem escolha, vale LOJA_PLANO. */
	public PlanoLoja plano() {
		String escolhido = config.obter().plano();
		return escolhido.isEmpty() ? planoPadrao : PlanoLoja.de(escolhido);
	}

	/** Opções ordenadas da mais barata para a mais cara. Vazia quando ainda falta o estado. */
	public List<OpcaoFrete> cotar(String cep, String uf, BigDecimal subtotal, Pacote pacote) {
		String cepNumeros = cep == null ? "" : cep.replaceAll("\\D", "");
		if (cepNumeros.length() == 8 && subtotal.signum() > 0) {
			List<OpcaoFrete> transportadoras = consultarMelhorEnvio(cepNumeros, subtotal, pacote);
			if (!transportadoras.isEmpty()) {
				return comRetirada(aplicarFreteGratis(transportadoras, subtotal, uf));
			}
		}
		return comRetirada(opcaoPadrao(subtotal, uf).map(List::of).orElse(List.of()));
	}

	/**
	 * Acrescenta a retirada no fim; sem nenhuma entrega cotada (estado em branco) fica vazia como antes.
	 * No plano básico a retirada é a única opção (se faltar o endereço, mantém a entrega para o checkout não travar).
	 */
	private List<OpcaoFrete> comRetirada(List<OpcaoFrete> opcoes) {
		FreteConfig cfg = config.obter();
		boolean ligada = (cfg.retirada() || plano().soRetirada()) && !cfg.enderecoRetirada().isEmpty();
		if (opcoes.isEmpty() || (!ligada && !cfg.uberFlash())) {
			return opcoes;
		}
		List<OpcaoFrete> resultado = new ArrayList<>(plano().soRetirada() && ligada ? List.of() : opcoes);
		if (ligada) {
			resultado.add(new OpcaoFrete(CODIGO_RETIRADA, "Retirar na loja", BigDecimal.ZERO.setScale(2),
					Math.max(1, cfg.diasExtras()), "LOJA", true));
		}
		if (cfg.uberFlash()) {
			// Valor da corrida varia com a distância: fica R$ 0 no pedido e a loja combina com o cliente pelo WhatsApp.
			resultado.add(new OpcaoFrete(CODIGO_UBER_FLASH, "Uber Flash (a combinar)", BigDecimal.ZERO.setScale(2),
					Math.max(1, cfg.diasExtras()), "UBER", true));
		}
		return resultado;
	}

	/** true quando o checkout oferece Uber Flash (a combinar). */
	public boolean uberFlash() {
		return plano().temCheckout() && config.obter().uberFlash();
	}

	/** Endereço mostrado na opção de retirada; vazio quando ela está desligada. */
	public String enderecoRetirada() {
		FreteConfig cfg = config.obter();
		return cfg.retirada() || plano().soRetirada() ? cfg.enderecoRetirada() : "";
	}

	/** true quando o checkout cota pelas transportadoras: Melhor Envio ligado, com token, CEP de origem e alguma transportadora. */
	public boolean cotaPorTransportadora() {
		if (!plano().temMelhorEnvio() || !melhorEnvio.configurado()) {
			return false;
		}
		FreteConfig cfg = config.obter();
		return cfg.melhorEnvio() && cfg.cepOrigem().length() == 8 && !cfg.transportadoras().isEmpty();
	}

	/** A opção escolhida pelo código; sem código (ou código desconhecido) vale a mais barata. */
	public static Optional<OpcaoFrete> escolher(List<OpcaoFrete> opcoes, String codigo) {
		if (opcoes == null || opcoes.isEmpty()) {
			return Optional.empty();
		}
		String procurado = codigo == null ? "" : codigo.trim();
		return opcoes.stream().filter(o -> o.codigo().equals(procurado)).findFirst()
				.or(() -> Optional.of(opcoes.get(0)));
	}

	// ---------------------------------------------------------------- apoio

	/** Opções das transportadoras ligadas em Configurações. Vazia quando desligado, sem token ou fora do ar. */
	private List<OpcaoFrete> consultarMelhorEnvio(String cepDestino, BigDecimal subtotal, Pacote pacote) {
		if (!plano().temMelhorEnvio() || !melhorEnvio.configurado()) {
			return List.of();
		}
		FreteConfig cfg = config.obter();
		String origem = cfg.cepOrigem();
		if (!cfg.melhorEnvio() || origem.length() != 8) {
			return List.of();
		}
		try {
			List<OpcaoFrete> opcoes = new ArrayList<>();
			for (CotacaoMelhorEnvio.ServicoEnvio sv : melhorEnvio.cotar(cfg.ambiente(), origem, cepDestino, pacote, subtotal)) {
				if (cfg.ativa(sv.empresa())) {
					opcoes.add(new OpcaoFrete(PREFIXO_MELHOR_ENVIO + sv.id(), nomeDaOpcao(sv),
							sv.valor().add(cfg.acrescimo()).setScale(2, RoundingMode.HALF_UP), sv.prazoDias() + cfg.diasExtras(),
							"MELHOR_ENVIO", false));
				}
			}
			opcoes.sort(Comparator.comparing(OpcaoFrete::valor).thenComparingInt(OpcaoFrete::prazoDias));
			return opcoes;
		} catch (MelhorEnvioIndisponivelException e) {
			log.warn("Sem cotação do Melhor Envio: {}", e.getMessage());
			return List.of();
		}
	}

	/** "Correios PAC", "Jadlog .Package": empresa + serviço, sem repetir a empresa quando o serviço já a traz. */
	static String nomeDaOpcao(CotacaoMelhorEnvio.ServicoEnvio sv) {
		String servico = sv.nome();
		String nome = servico.toLowerCase().startsWith(sv.empresa().toLowerCase()) ? servico : sv.empresa() + " " + servico;
		return nome.length() > 60 ? nome.substring(0, 60) : nome; // cabe no campo do pedido
	}

	private List<OpcaoFrete> aplicarFreteGratis(List<OpcaoFrete> opcoes, BigDecimal subtotal, String uf) {
		BigDecimal minimo = PedidoService.minimoFreteGratis(uf);
		if (minimo == null || subtotal.compareTo(minimo) < 0) {
			return opcoes;
		}
		List<OpcaoFrete> resultado = new ArrayList<>(opcoes);
		resultado.set(0, resultado.get(0).comValorGratis()); // a mais barata fica por conta da loja
		return resultado;
	}

	private Optional<OpcaoFrete> opcaoPadrao(BigDecimal subtotal, String uf) {
		BigDecimal valor = PedidoService.calcularFrete(subtotal, uf);
		if (valor == null) {
			return Optional.empty(); // estado ainda não informado
		}
		int dias = prazos.buscar(uf).map(p -> p.diasMax()).orElse(10);
		return Optional.of(new OpcaoFrete(CODIGO_PADRAO, "Entrega padrão", valor, dias, "LOJA", valor.signum() == 0));
	}
}
