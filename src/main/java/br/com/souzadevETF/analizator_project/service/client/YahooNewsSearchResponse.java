package br.com.souzadevETF.analizator_project.service.client;

import java.util.List;
import java.util.Set;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record YahooNewsSearchResponse(
		List<YahooNewsItem> news) {

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record YahooNewsItem(
			String uuid,
			String title,
			String publisher,
			String link,
			Long providerPublishTime,
			YahooNewsThumbnail thumbnail,
			Set<String> relatedTickers) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record YahooNewsThumbnail(
			List<YahooNewsThumbnailResolution> resolutions) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record YahooNewsThumbnailResolution(
			String url,
			Integer width,
			Integer height,
			String tag) {
	}
}
