package com.example.nazomocambique.model;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.random.RandomGenerator;

/**
 * Easter egg: buscar "aproveitando o assunto" abre a "Sessão da Matilha", com paródias de filmes e resenhas besteirol
 * do letraA. Tudo inventado: nada de pôster ou trecho de filme de verdade.
 */
public final class SessaoMatilha {

	public static final String FRASE = "aproveitando o assunto";
	public static final String RESENHISTA = "letraA";
	public static final List<String> AMIGOS = List.of("@knando", "@rodr1sk", "@nazoM05", "@mocambiquedestroyer");
	public static final int POR_SESSAO = 4;

	public record Filme(String titulo, int patinhas, String piada, String cartaz) {
		public List<Integer> getEscala() {
			return java.util.stream.IntStream.rangeClosed(1, 5).boxed().toList();
		}
	}

	/** Filme sorteado para a tela, já com o amigo da vez e a resenha montada. */
	public record Resenha(String titulo, int patinhas, String amigo, String texto, String cartaz) {
		/** Curtidas de mentira, fixas por filme (o "site" precisa parecer movimentado). */
		public int getCurtidas() {
			return 120 + Math.floorMod(titulo.hashCode(), 880);
		}

		public List<Integer> getEscala() {
			return java.util.stream.IntStream.rangeClosed(1, 5).boxed().toList();
		}
	}

	static final List<Filme> FILMES = List.of(
			new Filme("O Senhor dos Bonés", 5, "Três horas de filme e ninguém tirou o boné. Chorei quando o aba reta voltou pra casa.", "senhor-dos-bones.webp"),
			new Filme("Velozes e Moletons", 4, "Drift na serra, todo mundo de capuz porque tava 12 graus. Família é tudo, inclusive o GG.", "velozes-e-moletons.webp"),
			new Filme("Procurando o Tamanho M", 3, "Uma jornada épica por uma prateleira vazia. Spoiler: tava no Outlet.", "procurando-o-tamanho-m.webp"),
			new Filme("O Poderoso Chefinho do Estoque", 5, "Um buldogue que conta peça por peça. Me fez uma proposta que eu não pude recusar: frete grátis.", "poderoso-chefinho-do-estoque.webp"),
			new Filme("Harry Potter e o Provador Secreto", 4, "Entrou com uma calça, saiu com três. Magia ou crediário? Nunca saberemos.", "harry-potter-provador-secreto.webp"),
			new Filme("De Volta para o Outlet", 4, "O cara volta no tempo só pra pegar a promoção de ontem. Roteiro perfeito, sem furos.", "de-volta-para-o-outlet.webp"),
			new Filme("Titanic: Um Iceberg de Descontos", 2, "Tinha espaço pra dois no frete grátis, mas o cupom só valia pra um. Polêmico.", "titanic-iceberg-de-descontos.webp"),
			new Filme("Matrix: A Pílula do Tamanho Certo", 4, "Pílula azul: você veste P. Pílula vermelha: descobre que o oversized sempre foi a resposta.", "matrix-pilula-do-tamanho-certo.webp"),
			new Filme("Tropa de Elite: Missão Dada é Peça Passada", 5, "O capitão manda dobrar o moletom em 4 segundos. Pede pra sair? Só depois do checkout.", "tropa-de-elite-peca-passada.webp"),
			new Filme("Esqueceram de Mim no Provador", 4, "A família viajou e o moleque ficou experimentando jaqueta. Final feliz: levou com desconto.", "esqueceram-de-mim-no-provador.webp"),
			new Filme("Astros Wars: A Ameaça do Boleto Vencido", 3, "Que o Pix esteja com você. O boleto venceu no segundo ato e ninguém se recuperou.", "astros-wars.webp"),
			new Filme("Triassic Park: O Parque dos Descontos", 3, "Os dinossauros só queriam chegar primeiro na Black Friday. Dá pra entender.", "triassic-park.webp"));

	static final List<String> CURIOSIDADES = List.of(
			"Um moletom tem, em média, um bolso a mais do que você usa.",
			"O tamanho M é o mais procurado e, por coincidência, o primeiro a sumir.",
			"Nenhum boné foi tirado durante a produção desta página.",
			"Calça cargo: tantos bolsos que você perde a chave dentro dela mesma.",
			"Estudos da matilha mostram que todo oversized é tamanho único na alma.",
			"O buldogue segurança não sabe ler, mas sabe quando você esqueceu o carrinho.",
			"Ninguém nunca devolveu um moletom por estar quente demais.",
			"Frete grátis aumenta a felicidade em 37%. Número inventado agora, mas parece certo.");

	/** Abertura da 1ª resenha: a frase secreta. As outras variam para o bordão não se repetir em todo card. */
	static final String ABERTURA_FRASE = "Aproveitando o assunto, nesse fim de semana eu assisti %s com o %s. ";
	static final List<String> ABERTURAS = List.of(
			"Sexta à noite eu e o %2$s colocamos %1$s. ",
			"O %2$s me arrastou pro cinema pra ver %1$s. ",
			"Maratonei %1$s no domingo, indicação do %2$s. ",
			"Dei uma chance para %1$s porque o %2$s não parava de falar dele. ",
			"Vi %1$s com o %2$s e a pipoca acabou nos trailers. ");

	private SessaoMatilha() {
	}

	/** A busca é a frase secreta? Ignora maiúsculas, acentos e espaços extras. */
	public static boolean ehAFrase(String busca) {
		if (busca == null) {
			return false;
		}
		String t = Normalizer.normalize(busca, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
				.toLowerCase(Locale.ROOT).replaceAll("[^a-z ]", " ").trim().replaceAll("\\s+", " ");
		return FRASE.equals(t);
	}

	/** {@link #POR_SESSAO} filmes diferentes, cada um com um amigo sorteado. */
	public static List<Resenha> sortear(RandomGenerator sorte) {
		List<Filme> filmes = new ArrayList<>(FILMES);
		Collections.shuffle(filmes, sorte instanceof java.util.Random r ? r : new java.util.Random(sorte.nextLong()));
		List<String> aberturas = new ArrayList<>(ABERTURAS);
		Collections.shuffle(aberturas, sorte instanceof java.util.Random r ? r : new java.util.Random(sorte.nextLong()));
		aberturas.add(0, ABERTURA_FRASE);
		List<Resenha> resenhas = new ArrayList<>();
		for (int i = 0; i < POR_SESSAO; i++) {
			Filme f = filmes.get(i);
			String amigo = AMIGOS.get(sorte.nextInt(AMIGOS.size()));
			resenhas.add(new Resenha(f.titulo(), f.patinhas(), amigo, String.format(aberturas.get(i), f.titulo(), amigo) + f.piada(),
					f.cartaz()));
		}
		return resenhas;
	}

	/** O resto do catálogo (cartaz e nota, sem resenha), para a fileira "Também no catálogo". */
	public static List<Filme> outros(List<Resenha> sorteadas) {
		var vistos = sorteadas.stream().map(Resenha::titulo).toList();
		return FILMES.stream().filter(f -> !vistos.contains(f.titulo())).toList();
	}

	public static String curiosidade(RandomGenerator sorte) {
		return CURIOSIDADES.get(sorte.nextInt(CURIOSIDADES.size()));
	}
}
