package br.com.souzadevETF.analizator_project.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

import lombok.Getter;
import lombok.Setter;

@ConfigurationProperties(prefix = "analizator.market-data")
@Getter
@Setter
public class MarketDataProperties {

	private boolean fallbackEnabled = true;

	/**
	 * O Yahoo rejeita o User-Agent padrão do cliente HTTP do Java, por isso é
	 * necessário enviar um identificador de navegador.
	 */
	private String userAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
			+ "(KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36";
	private Duration connectTimeout = Duration.ofSeconds(5);
	private Duration readTimeout = Duration.ofSeconds(10);

	private final Yahoo yahoo = new Yahoo();
	private final Brapi brapi = new Brapi();
	private final Finnhub finnhub = new Finnhub();

	@Getter
	@Setter
	public static class Yahoo {
		private boolean enabled = true;
		private String baseUrl = "https://query1.finance.yahoo.com/v8/finance/chart";
	}

	@Getter
	@Setter
	public static class Brapi {
		private String baseUrl = "https://brapi.dev/api";
		private String token = "";
	}

	@Getter
	@Setter
	public static class Finnhub {
		private String baseUrl = "https://finnhub.io/api/v1";
		private String token = "";
	}
}
