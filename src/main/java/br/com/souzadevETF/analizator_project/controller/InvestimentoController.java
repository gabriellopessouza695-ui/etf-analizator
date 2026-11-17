package br.com.souzadevETF.analizator_project.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import br.com.souzadevETF.analizator_project.controller.CatalogoController.IdCriado;
import br.com.souzadevETF.analizator_project.persistence.dao.CarteiraDao;
import br.com.souzadevETF.analizator_project.persistence.dao.InvestidorDao;
import br.com.souzadevETF.analizator_project.persistence.dao.RelatorioDao;
import br.com.souzadevETF.analizator_project.persistence.dao.TransacaoDao;
import br.com.souzadevETF.analizator_project.persistence.model.Carteira;
import br.com.souzadevETF.analizator_project.persistence.model.ExposicaoSetorial;
import br.com.souzadevETF.analizator_project.persistence.model.Investidor;
import br.com.souzadevETF.analizator_project.persistence.model.PatrimonioInvestidor;
import br.com.souzadevETF.analizator_project.persistence.model.PosicaoCarteira;
import br.com.souzadevETF.analizator_project.persistence.model.ProventoRecebido;
import br.com.souzadevETF.analizator_project.persistence.model.ResumoGestora;
import br.com.souzadevETF.analizator_project.persistence.model.SobreposicaoEtfs;
import br.com.souzadevETF.analizator_project.persistence.model.Transacao;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/** Investidores, carteiras, transações e relatórios analíticos. */
@RestController
@RequestMapping("/v1/db")
@RequiredArgsConstructor
@Tag(name = "Banco — Investimentos", description = "Investidores, carteiras, transações e relatórios (JDBC puro)")
public class InvestimentoController {

	private final InvestidorDao investidorDao;
	private final CarteiraDao carteiraDao;
	private final TransacaoDao transacaoDao;
	private final RelatorioDao relatorioDao;

	// ---------------------------------------------------------------- investidores

	@GetMapping("/investidores")
	@Operation(summary = "Listar investidores")
	public List<Investidor> listarInvestidores() {
		return investidorDao.listar();
	}

	@PostMapping("/investidores")
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(summary = "Cadastrar investidor")
	public IdCriado inserirInvestidor(@RequestBody Investidor investidor) {
		return new IdCriado(investidorDao.inserir(investidor));
	}

	@DeleteMapping("/investidores/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Excluir investidor (carteiras e transações saem junto)")
	public void excluirInvestidor(@PathVariable int id) {
		investidorDao.excluir(id);
	}

	// ---------------------------------------------------------------- carteiras

	@GetMapping("/carteiras")
	@Operation(summary = "Listar carteiras (filtro opcional por investidor)")
	public List<Carteira> listarCarteiras(@RequestParam(required = false) Integer investidor) {
		return carteiraDao.listar(investidor);
	}

	@PostMapping("/investidores/{id}/carteiras")
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(summary = "Criar carteira para o investidor")
	public IdCriado inserirCarteira(@PathVariable int id, @RequestBody Carteira carteira) {
		return new IdCriado(carteiraDao.inserir(id, carteira));
	}

	@DeleteMapping("/carteiras/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Excluir carteira (transações saem junto)")
	public void excluirCarteira(@PathVariable int id) {
		carteiraDao.excluir(id);
	}

	// ---------------------------------------------------------------- transações

	@GetMapping("/carteiras/{id}/transacoes")
	@Operation(summary = "Transações da carteira")
	public List<Transacao> listarTransacoes(@PathVariable int id) {
		return transacaoDao.listar(id);
	}

	@PostMapping("/carteiras/{id}/transacoes")
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(summary = "Registrar compra (C) ou venda (V)")
	public IdCriado inserirTransacao(@PathVariable int id, @RequestBody Transacao transacao) {
		return new IdCriado(transacaoDao.inserir(id, transacao));
	}

	@DeleteMapping("/transacoes/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Excluir transação (bloqueado se deixar o saldo negativo)")
	public void excluirTransacao(@PathVariable int id) {
		transacaoDao.excluir(id);
	}

	@GetMapping("/carteiras/{id}/posicao")
	@Operation(summary = "Posição consolidada da carteira (visão vw_posicao_carteira)")
	public List<PosicaoCarteira> posicao(@PathVariable int id) {
		return transacaoDao.posicao(id);
	}

	@GetMapping("/carteiras/{id}/exposicao-setorial")
	@Operation(summary = "Exposição setorial look-through (carteira → ETF → composição → setor)")
	public List<ExposicaoSetorial> exposicaoSetorial(@PathVariable int id) {
		return relatorioDao.exposicaoSetorial(id);
	}

	// ---------------------------------------------------------------- relatórios

	@GetMapping("/relatorios/sobreposicao")
	@Operation(summary = "Pares de ETFs com ativos em comum")
	public List<SobreposicaoEtfs> sobreposicao(@RequestParam(defaultValue = "3") int minimo) {
		return relatorioDao.sobreposicao(minimo);
	}

	@GetMapping("/relatorios/patrimonio")
	@Operation(summary = "Patrimônio por investidor e moeda")
	public List<PatrimonioInvestidor> patrimonio() {
		return relatorioDao.patrimonio();
	}

	@GetMapping("/relatorios/gestoras")
	@Operation(summary = "Resumo por gestora: ETFs, taxa média e índices")
	public List<ResumoGestora> resumoGestoras() {
		return relatorioDao.resumoGestoras();
	}

	@GetMapping("/relatorios/proventos")
	@Operation(summary = "Proventos recebidos pelas carteiras no período")
	public List<ProventoRecebido> proventosRecebidos(@RequestParam(defaultValue = "12") int meses) {
		return relatorioDao.proventosRecebidos(meses);
	}
}
