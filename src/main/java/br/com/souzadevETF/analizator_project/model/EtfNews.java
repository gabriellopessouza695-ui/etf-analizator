package br.com.souzadevETF.analizator_project.model;

import java.time.Instant;
import java.util.List;

import lombok.Builder;

@Builder
public record EtfNews(
		String ticker,
		Market market,
		String searchQuery,
		List<NewsItem> items) {

	@Builder
	public record NewsItem(
			String id,
			String title,
			String publisher,
			String url,
			Instant publishedAt,
			String thumbnailUrl) {
	}
}
