package com.news.detector;


import static spark.Spark.*;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.json.JSONArray;
import org.json.JSONObject;

import edu.stanford.nlp.pipeline.*;
import edu.stanford.nlp.ling.CoreAnnotations;
import edu.stanford.nlp.sentiment.SentimentCoreAnnotations;
import edu.stanford.nlp.util.CoreMap;

import java.util.Properties;


public class App {
        public static String fetchNews(String topic) {
        String apiKey = "0f178099a6574ca2978e71a3340e49e9";
        String url = "https://newsapi.org/v2/everything?q=" + topic + "&apiKey=" + apiKey;

        try {
            HttpClient client = HttpClient.newHttpClient();
            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            JSONObject json = new JSONObject(response.body());

            JSONArray articles = json.getJSONArray("articles");
            StringBuilder newsList = new StringBuilder("<h3>Related News:</h3><ul>");
            for (int i = 0; i < Math.min(5, articles.length()); i++) {
                JSONObject article = articles.getJSONObject(i);
                String title = article.getString("title");
                String link = article.getString("url");
                newsList.append("<li><a href='").append(link).append("' target='_blank'>")
                        .append(title).append("</a></li>");
            }
            newsList.append("</ul>");
            return newsList.toString();
        } catch (Exception e) {
            e.printStackTrace();
            return "<p>Could not fetch news 🥲</p>";
        }
    }

    public static String analyzeSentiment(String text) {
        Properties props = new Properties();
        props.setProperty("annotators", "tokenize,ssplit,pos,parse,sentiment");
        StanfordCoreNLP pipeline = new StanfordCoreNLP(props);
    
        CoreDocument doc = new CoreDocument(text);
        pipeline.annotate(doc);
    
        int total = 0;
        int score = 0;
    
        for (CoreSentence sentence : doc.sentences()) {
            String sentiment = sentence.sentiment();
            int value = 2; // default
            switch (sentiment) {
                case "Very negative":
                    value = 0;
                    break;
                case "Negative":
                    value = 1;
                    break;
                case "Neutral":
                    value = 2;
                    break;
                case "Positive":
                    value = 3;
                    break;
                case "Very positive":
                    value = 4;
                    break;
            }
            score += value;
            total++;
        }
    
        double avg = total == 0 ? 2 : (double) score / total;
        return String.format("%.2f", avg); // returns average score as string
    }
    public static void main(String[] args) {
        port(4567); // server on http://localhost:4567

        // Serve static files (like your index.html)
        staticFiles.location("/public"); // looks inside src/main/resources/public

        // Handle form POST
        post("/analyze", (req, res) -> {
            String topic = req.queryParams("topic");
            String content = req.queryParams("content");

            // Set up the Stanford NLP pipeline
            Properties props = new Properties();
            props.setProperty("annotators", "tokenize,ssplit,pos,parse,sentiment");
            StanfordCoreNLP pipeline = new StanfordCoreNLP(props);

            // Annotate the content
            Annotation annotation = pipeline.process(content);
            int total = 0;
            int score = 0;

            for (CoreMap sentence : annotation.get(CoreAnnotations.SentencesAnnotation.class)) {
                String sentiment = sentence.get(SentimentCoreAnnotations.SentimentClass.class);
                int value = 2; // default neutral

                switch (sentiment) {
                    case "Very negative": value = 0; break;
                    case "Negative": value = 1; break;
                    case "Neutral": value = 2; break;
                    case "Positive": value = 3; break;
                    case "Very positive": value = 4; break;
                }

                score += value;
                total++;
            }

            double avgScore = (total == 0) ? 2.0 : ((double) score / total); 
            String news = fetchNews(topic);

            String sentimentLabel;
            String color;

            if (avgScore <= 1.5) {
                sentimentLabel = "Aggressive";
                color = "red";
            } else if (avgScore <= 2.5) {
                sentimentLabel = "Neutral";
                color = "orange";
            } else {
                sentimentLabel = "Positive";
                color = "green";
            }

            String styledNewsHtml = 
                "<html>" +
                "<head>" +
                "<style>" +
                "body { font-family: Arial, sans-serif; background-color: #f8f9fa; color: #333; padding: 20px; }" +
                "h2 { color: #111; }" +
                ".tag { font-weight: bold; color: " + color + "; }" +
                "ul { padding-left: 20px; }" +
                "li { margin-bottom: 10px; }" +
                "a { text-decoration: none; color: #0645AD; font-weight: bold; }" +
                "a:hover { text-decoration: underline; }" +
                "</style>" +
                "</head>" +
                "<body>" +
                "<h2>Topic: " + topic + "</h2>" +
                "<p>Sentiment: <span class='tag'>" + sentimentLabel + "</span></p>" +
                "<h3>Analyzed News:</h3>" +
                news +
                "</body></html>";
            return styledNewsHtml;

        });

    }
}
