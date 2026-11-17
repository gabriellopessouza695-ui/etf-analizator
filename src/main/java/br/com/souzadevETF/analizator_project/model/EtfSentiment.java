package br.com.souzadevETF.analizator_project.model;

import java.time.Instant;

import lombok.Builder;

/**
 * Sentimento agregado calculado por análise léxica dos títulos de notícias
 * recentes relacionadas ao ETF. Score varia de -100 (muito bearish)
 * a +100 (muito bullish).
 */
@Builder
public record EtfSentiment(
		String ticker,
		Market market,
		int score,
		SentimentLabel label,
		int analyzed,
		int bullishHits,
		int bearishHits,
		Instant computedAt) {

	public enum SentimentLabel {
		BULLISH, NEUTRAL, BEARISH
	}
}
