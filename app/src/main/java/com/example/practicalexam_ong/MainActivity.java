package com.example.practicalexam_ong;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {

    EditText searchInput;
    Button searchButton;
    TextView resultsText;

    ExecutorService executor;
    Handler handler;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        searchInput = findViewById(R.id.searchInput);
        searchButton = findViewById(R.id.searchButton);
        resultsText = findViewById(R.id.resultsText);

        executor = Executors.newSingleThreadExecutor();
        handler = new Handler(Looper.getMainLooper());

        searchButton.setOnClickListener(v -> performSearch());

        searchInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                performSearch();
                return true;
            }
            return false;
        });

        findViewById(R.id.navLatest).setOnClickListener(v ->
            Toast.makeText(this, getString(R.string.latest_tab_selected), Toast.LENGTH_SHORT).show());
        findViewById(R.id.navSearch).setOnClickListener(v ->
            Toast.makeText(this, getString(R.string.search_tab_selected), Toast.LENGTH_SHORT).show());
        findViewById(R.id.navSaved).setOnClickListener(v ->
            Toast.makeText(this, getString(R.string.saved_tab_selected), Toast.LENGTH_SHORT).show());
        findViewById(R.id.navAlerts).setOnClickListener(v ->
            Toast.makeText(this, getString(R.string.alerts_tab_selected), Toast.LENGTH_SHORT).show());
    }

    private void performSearch() {
        String topic = searchInput.getText().toString().trim();

        if (topic.isEmpty()) {
            Toast.makeText(this, getString(R.string.please_enter_research_topic), Toast.LENGTH_SHORT).show();
        } else {
            searchReferences(topic);
        }
    }

    private void searchReferences(String topic) {
        resultsText.setText(getString(R.string.searching_academic_references));
        searchButton.setEnabled(false);

        executor.execute(() -> {
            String result = getReferences(topic);
            handler.post(() -> {
                resultsText.setText(result);
                searchButton.setEnabled(true);
            });
        });
    }

    private String getReferences(String topic) {
        HttpURLConnection connection = null;

        try {
            String encodedTopic = URLEncoder.encode(topic, StandardCharsets.UTF_8.toString());

            String apiUrl = "https://api.openalex.org/works?search="
                    + encodedTopic
                    + "&per-page=10";

            URL url = new URL(apiUrl);
            connection = (HttpURLConnection) url.openConnection();

            connection.setRequestMethod("GET");
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(15000);

            int responseCode = connection.getResponseCode();

            if (responseCode != 200) {
                return getString(R.string.unable_to_retrieve_references);
            }

            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8)
            );

            StringBuilder response = new StringBuilder();
            String line;

            while ((line = reader.readLine()) != null) {
                response.append(line);
            }
            reader.close();

            JSONObject json = new JSONObject(response.toString());
            JSONArray results = json.getJSONArray("results");

            if (results.length() == 0) {
                return getString(R.string.no_academic_references_found);
            }

            StringBuilder output = new StringBuilder();

            for (int i = 0; i < results.length(); i++) {
                JSONObject item = results.getJSONObject(i);

                String title = item.optString("title", getString(R.string.untitled_research));
                String year = item.optString("publication_year", getString(R.string.unknown_year));
                String doi = item.optString("doi", "");

                JSONArray authors = item.optJSONArray("authorships");
                StringBuilder authorNames = new StringBuilder();

                if (authors != null) {
                    for (int j = 0; j < Math.min(authors.length(), 3); j++) {
                        JSONObject author = authors.getJSONObject(j).getJSONObject("author");
                        if (j > 0) {
                            authorNames.append(", ");
                        }
                        authorNames.append(author.optString("display_name", getString(R.string.unknown_author)));
                    }
                }

                output.append(i + 1).append(". ").append(title).append("\n\n");
                output.append("Authors: ").append(authorNames.length() > 0 ? authorNames : getString(R.string.not_available)).append("\n");
                output.append("Year: ").append(year).append("\n");
                output.append("DOI: ").append(doi.isEmpty() ? getString(R.string.not_available) : doi).append("\n");
                output.append("--------------------------------\n\n");
            }

            return output.toString();

        } catch (Exception e) {
            return getString(R.string.error_prefix) + e.getMessage() + getString(R.string.check_internet_connection);
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (executor != null) {
            executor.shutdownNow();
        }
    }
}
