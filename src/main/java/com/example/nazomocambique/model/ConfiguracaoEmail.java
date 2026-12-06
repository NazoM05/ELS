package com.example.nazomocambique.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Chave liga/desliga dos e-mails de pedido (uma linha só, id 1). Começa LIGADA: a loja avisa o cliente pelo mesmo
 * SMTP da recuperação de senha (sem SMTP configurado nada é enviado). O administrador pode desligar tudo, ou cada
 * tipo de aviso, em Admin > Pix, Cashback e e-mails.
 */
@Entity
@Table(name = "configuracao_email")
public class ConfiguracaoEmail {

	@Id
	private Long id = 1L;

	@Column(nullable = false)
	private boolean ativo = true;

	@Column(nullable = false)
	private boolean pedidoRecebido = true;

	@Column(nullable = false)
	private boolean pagamentoConfirmado = true;

	@Column(nullable = false)
	private boolean pedidoEnviado = true;

	@Column(nullable = false)
	private boolean pedidoEntregue = true;

	@Column(nullable = false)
	private boolean pedidoCancelado = true;

	public Long getId() { return id; }

	public boolean isAtivo() { return ativo; }
	public void setAtivo(boolean v) { ativo = v; }

	public boolean isPedidoRecebido() { return pedidoRecebido; }
	public void setPedidoRecebido(boolean v) { pedidoRecebido = v; }

	public boolean isPagamentoConfirmado() { return pagamentoConfirmado; }
	public void setPagamentoConfirmado(boolean v) { pagamentoConfirmado = v; }

	public boolean isPedidoEnviado() { return pedidoEnviado; }
	public void setPedidoEnviado(boolean v) { pedidoEnviado = v; }

	public boolean isPedidoEntregue() { return pedidoEntregue; }
	public void setPedidoEntregue(boolean v) { pedidoEntregue = v; }

	public boolean isPedidoCancelado() { return pedidoCancelado; }
	public void setPedidoCancelado(boolean v) { pedidoCancelado = v; }

	/** O aviso desta etapa está ligado? (etapas internas, como separação, nunca geram e-mail) */
	public boolean enviaPara(StatusPedido status) {
		if (!ativo || status == null) return false;
		return switch (status) {
			case AGUARDANDO_PAGAMENTO -> pedidoRecebido;
			case PAGO -> pagamentoConfirmado;
			case ENVIADO -> pedidoEnviado;
			case ENTREGUE -> pedidoEntregue;
			case CANCELADO -> pedidoCancelado;
			default -> false;
		};
	}
}
