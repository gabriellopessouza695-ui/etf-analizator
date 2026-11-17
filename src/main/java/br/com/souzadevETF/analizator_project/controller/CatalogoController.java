package br.com.souzadevETF.analizator_project.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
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

import br.com.souzadevETF.analizator_project.persistence.dao.AtivoDao;
import br.com.souzadevETF.analizator_project.persistence.dao.ComposicaoDao;
import br.com.souzadevETF.analizator_project.persistence.dao.CotacaoDao;
import br.com.souzadevETF.analizator_project.persistence.dao.EtfDao;
import br.com.souzadevETF.analizator_project.persistence.dao.GestoraDao;
import br.com.souzadevETF.analizator_project.persistence.dao.IndiceDao;
import br.com.souzadevETF.analizator_project.persistence.dao.MercadoDao;
import br.com.souzadevETF.analizator_project.persistence.dao.ProventoDao;
import br.com.souzadevETF.analizator_project.persistence.dao.SetorDao;
import br.com.souzadevETF.analizator_project.persistence.model.Ativo;
import br.com.souzadevETF.analizator_project.persistence.model.Cotacao;
import br.com.souzadevETF.analizator_project.persistence.model.EtfCadastro;
import br.com.souzadevETF.analizator_project.persistence.model.Gestora;
import br.com.souzadevETF.analizator_project.persistence.model.IndiceReferencia;
import br.com.souzadevETF.analizator_project.persistence.model.ItemComposicao;
import br.com.souzadevETF.analizator_project.persistence.model.Mercado;
import br.com.souzadevETF.analizator_project.persistence.model.Provento;
import br.com.souzadevETF.analizator_project.persistence.model.Setor;
import br.com.souzadevETF.analizator_project.service.CotacaoImportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * Cadastro e consulta do catálogo persistido no PostgreSQL: mercados,
 * gestoras, índices, setores, ETFs, ativos, composição, cotações e proventos.
 */
@RestController
@RequestMapping("/v1/db")
@RequiredArgsConstructor
@Tag(name = "Banco — Catálogo", description = "CRUD do catálogo de ETFs no PostgreSQL (JDBC puro)")
public class CatalogoController {

	private final MercadoDao mercadoDao;
	private final GestoraDao gestoraDao;
	private final IndiceDao indiceDao;
	private final SetorDao setorDao;
	private final EtfDao etfDao;
	private final AtivoDao ativoDao;
	private final ComposicaoDao composicaoDao;
	private final CotacaoDao cotacaoDao;
	private final ProventoDao proventoDao;
	private final CotacaoImportService cotacaoImportService;

	public record IdCriado(int id) {
	}

	public record ResultadoImportacao(String ticker, int cotacoesGravadas) {
	}

	// ---------------------------------------------------------------- mercados

	@GetMapping("/mercados")
	@Operation(summary = "Listar mercados")
	public List<Mercado> listarMercados() {
		return mercadoDao.listar();
	}

	// ---------------------------------------------------------------- gestoras

	@GetMapping("/gestoras")
	@Operation(summary = "Listar gestoras")
	public List<Gestora> listarGestoras() {
		return gestoraDao.listar();
	}

	@PostMapping("/gestoras")
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(summary = "Cadastrar gestora")
	public IdCriado inserirGestora(@RequestBody Gestora gestora) {
		return new IdCriado(gestoraDao.inserir(gestora));
	}

	@DeleteMapping("/gestoras/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Excluir gestora (bloqueado se houver ETFs)")
	public void excluirGestora(@PathVariable int id) {
		gestoraDao.excluir(id);
	}

	// ---------------------------------------------------------------- índices

	@GetMapping("/indices")
	@Operation(summary = "Listar índices de referência")
	public List<IndiceReferencia> listarIndices() {
		return indiceDao.listar();
	}

	@PostMapping("/indices")
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(summary = "Cadastrar índice de referência")
	public IdCriado inserirIndice(@RequestBody IndiceReferencia indice) {
		return new IdCriado(indiceDao.inserir(indice));
	}

	// ---------------------------------------------------------------- setores

	@GetMapping("/setores")
	@Operation(summary = "Listar setores")
	public List<Setor> listarSetores() {
		return setorDao.listar();
	}

	@PostMapping("/setores")
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(summary = "Cadastrar setor")
	public IdCriado inserirSetor(@RequestBody Setor setor) {
		return new IdCriado(setorDao.inserir(setor));
	}

	// ---------------------------------------------------------------- ETFs

	@GetMapping("/etfs")
	@Operation(summary = "Listar ETFs cadastrados (filtro opcional por mercado)")
	public List<EtfCadastro> listarEtfs(@RequestParam(required = false) String mercado) {
		return etfDao.listar(mercado);
	}

	@GetMapping("/etfs/{id}")
	@Operation(summary = "Buscar ETF cadastrado por id")
	public EtfCadastro buscarEtf(@PathVariable int id) {
		return etfDao.buscarPorId(id);
	}

	@PostMapping("/etfs")
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(summary = "Cadastrar ETF")
	public IdCriado inserirEtf(@RequestBody EtfCadastro etf) {
		return new IdCriado(etfDao.inserir(etf));
	}

	@DeleteMapping("/etfs/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Excluir ETF (cotações, proventos e composição saem junto)")
	public void excluirEtf(@PathVariable int id) {
		etfDao.excluir(id);
	}

	// ---------------------------------------------------------------- ativos

	@GetMapping("/ativos")
	@Operation(summary = "Listar ativos (filtros: tipo ACAO/TITULO/OUTRO e busca por ticker/nome)")
	public List<Ativo> listarAtivos(
			@RequestParam(required = false) String tipo,
			@RequestParam(required = false) String busca) {
		return ativoDao.listar(tipo, busca);
	}

	@PostMapping("/ativos")
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(summary = "Cadastrar ativo e sua subclasse (ação/título) numa única transação")
	public IdCriado inserirAtivo(@RequestBody Ativo ativo) {
		return new IdCriado(ativoDao.inserir(ativo));
	}

	@DeleteMapping("/ativos/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Excluir ativo (bloqueado se fizer parte de alguma composição)")
	public void excluirAtivo(@PathVariable int id) {
		ativoDao.excluir(id);
	}

	// ---------------------------------------------------------------- composição

	@GetMapping("/etfs/{id}/composicao")
	@Operation(summary = "Composição mais recente do ETF")
	public List<ItemComposicao> listarComposicao(@PathVariable int id) {
		return composicaoDao.listarAtual(id);
	}

	@PostMapping("/etfs/{id}/composicao")
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(summary = "Incluir ativo na composição do ETF")
	public void inserirComposicao(@PathVariable int id, @RequestBody ItemComposicao item) {
		composicaoDao.inserir(id, item);
	}

	@DeleteMapping("/etfs/{id}/composicao/{idAtivo}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Remover ativo da composição do ETF numa data de referência")
	public void excluirComposicao(
			@PathVariable int id,
			@PathVariable int idAtivo,
			@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataReferencia) {
		composicaoDao.excluir(id, idAtivo, dataReferencia);
	}

	// ---------------------------------------------------------------- cotações

	@GetMapping("/etfs/{id}/cotacoes")
	@Operation(summary = "Cotações do ETF (mais recentes primeiro)")
	public List<Cotacao> listarCotacoes(@PathVariable int id, @RequestParam(defaultValue = "30") int limite) {
		return cotacaoDao.listar(id, Math.max(1, Math.min(limite, 500)));
	}

	@PostMapping("/etfs/{id}/cotacoes")
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(summary = "Lançar cotação manualmente")
	public void inserirCotacao(@PathVariable int id, @RequestBody Cotacao cotacao) {
		cotacaoDao.inserir(id, cotacao);
	}

	@PostMapping("/etfs/{id}/cotacoes/importar")
	@Operation(summary = "Importar cotações diárias do Yahoo para o banco (upsert em lote)")
	public ResultadoImportacao importarCotacoes(@PathVariable int id, @RequestParam(defaultValue = "3mo") String range) {
		EtfCadastro etf = etfDao.buscarPorId(id);
		return new ResultadoImportacao(etf.ticker(), cotacaoImportService.importar(etf, range));
	}

	// ---------------------------------------------------------------- proventos

	@GetMapping("/etfs/{id}/proventos")
	@Operation(summary = "Proventos do ETF")
	public List<Provento> listarProventos(@PathVariable int id) {
		return proventoDao.listar(id);
	}

	@PostMapping("/etfs/{id}/proventos")
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(summary = "Cadastrar provento")
	public IdCriado inserirProvento(@PathVariable int id, @RequestBody Provento provento) {
		return new IdCriado(proventoDao.inserir(id, provento));
	}

	@DeleteMapping("/proventos/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Excluir provento")
	public void excluirProvento(@PathVariable int id) {
		proventoDao.excluir(id);
	}
}
