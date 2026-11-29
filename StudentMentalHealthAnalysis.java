import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.knowm.xchart.*;
import org.knowm.xchart.style.Styler;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * Student Mental Health & Performance Analysis
 * Java conversion of the original Python EDA workflow.
 *
 * Run: mvn compile exec:java -Dexec.args="MentalHealthSurvey.csv"
 */
public class StudentMentalHealthAnalysis {
    private static final String[] NUMERIC_COLUMNS = {
        "age", "study_satisfaction", "academic_workload", "academic_pressure",
        "financial_concerns", "social_relationships", "depression", "anxiety",
        "isolation", "future_insecurity", "total_score"
    };

    public static void main(String[] args) throws Exception {
        Path csvPath = Paths.get(args.length > 0 ? args[0] : "MentalHealthSurvey.csv");
        if (!Files.exists(csvPath)) {
            System.err.println("Dataset not found: " + csvPath.toAbsolutePath());
            System.err.println("Download MentalHealthSurvey.csv from the original GitHub repository and place it here.");
            return;
        }

        List<Map<String, String>> rows = loadCsv(csvPath);
        if (rows.isEmpty()) {
            System.out.println("No data rows found.");
            return;
        }

        System.out.println("\\n=== STUDENT MENTAL HEALTH & PERFORMANCE ANALYSIS ===");
        System.out.println("Rows loaded: " + rows.size());
        System.out.println("Columns: " + rows.get(0).size());

        inspectData(rows);
        List<Map<String, String>> cleaned = removeDuplicates(rows);
        writeCleanedCsv(cleaned, Paths.get("cleaned_student_mental_health.csv"));
        System.out.println("\\nDuplicate rows removed: " + (rows.size() - cleaned.size()));
        System.out.println("Cleaned dataset saved: cleaned_student_mental_health.csv");

        printDescriptiveStatistics(cleaned);
        printGroupAverages(cleaned, "sports_engagement", "anxiety");
        printGroupAverages(cleaned, "academic_year", "depression");
        printPearsonCorrelation(cleaned, "academic_pressure", "depression");
        printPearsonCorrelation(cleaned, "anxiety", "depression");

        createBarChart(cleaned, "academic_year", "depression",
                "Average Depression Score by Academic Year",
                "Academic Year", "Average Depression", "depression_by_academic_year.png");
        createBarChart(cleaned, "sports_engagement", "anxiety",
                "Average Anxiety Score by Sports Engagement",
                "Sports Engagement", "Average Anxiety", "anxiety_by_sports_engagement.png");
        createHistogram(cleaned, "total_score", "Distribution of Total Mental Health Score",
                "Total Score", "Frequency", "total_score_distribution.png");

        System.out.println("\\nAnalysis complete. Charts and cleaned CSV are saved in the project folder.");
        System.out.println("Note: This is descriptive analysis, not a clinical diagnosis.");
    }

    private static List<Map<String, String>> loadCsv(Path path) throws IOException {
        List<Map<String, String>> data = new ArrayList<>();
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8);
             CSVParser parser = CSVFormat.DEFAULT.builder()
                     .setHeader().setSkipHeaderRecord(true).setTrim(true).build().parse(reader)) {
            for (CSVRecord record : parser) {
                Map<String, String> row = new LinkedHashMap<>();
                for (Map.Entry<String, String> entry : record.toMap().entrySet()) {
                    String key = entry.getKey().trim(); // also normalizes the source header "academic_workload "
                    String value = entry.getValue();
                    row.put(key, value == null ? "" : value.trim());
                }
                // Match the original notebook feature engineering: sum every numeric column.
                double totalScore = 0.0;
                for (String value : row.values()) {
                    Double number = parseDouble(value);
                    if (number != null) totalScore += number;
                }
                row.put("total_score", String.valueOf((int) totalScore));
                data.add(row);
            }
        }
        return data;
    }

    private static void inspectData(List<Map<String, String>> rows) {
        System.out.println("\\n--- Missing Value Check ---");
        Set<String> columns = rows.get(0).keySet();
        for (String column : columns) {
            long missing = rows.stream().filter(r -> r.getOrDefault(column, "").isBlank()).count();
            System.out.printf("%-28s %d%n", column, missing);
        }
    }

    private static List<Map<String, String>> removeDuplicates(List<Map<String, String>> rows) {
        Set<Map<String, String>> unique = new LinkedHashSet<>(rows);
        return new ArrayList<>(unique);
    }

    private static void printDescriptiveStatistics(List<Map<String, String>> rows) {
        System.out.println("\\n--- Descriptive Statistics ---");
        System.out.printf("%-25s %10s %10s %10s %10s %10s%n",
                "Metric", "Count", "Mean", "Min", "Median", "Max");
        for (String column : NUMERIC_COLUMNS) {
            List<Double> values = numericValues(rows, column);
            if (values.isEmpty()) continue;
            Collections.sort(values);
            double mean = values.stream().mapToDouble(Double::doubleValue).average().orElse(0);
            double median = values.size() % 2 == 0
                    ? (values.get(values.size()/2 - 1) + values.get(values.size()/2)) / 2
                    : values.get(values.size()/2);
            System.out.printf("%-25s %10d %10.2f %10.2f %10.2f %10.2f%n",
                    column, values.size(), mean, values.get(0), median, values.get(values.size()-1));
        }
    }

    private static void printGroupAverages(List<Map<String, String>> rows, String groupColumn, String metric) {
        Map<String, List<Double>> groups = new TreeMap<>();
        for (Map<String, String> row : rows) {
            String group = row.getOrDefault(groupColumn, "Unknown");
            Double value = parseDouble(row.get(metric));
            if (value != null) groups.computeIfAbsent(group, k -> new ArrayList<>()).add(value);
        }
        System.out.println("\\n--- " + metric + " by " + groupColumn + " ---");
        for (Map.Entry<String, List<Double>> entry : groups.entrySet()) {
            double avg = entry.getValue().stream().mapToDouble(Double::doubleValue).average().orElse(0);
            System.out.printf("%-30s average=%.2f (n=%d)%n",
                    entry.getKey(), avg, entry.getValue().size());
        }
    }

    private static void printPearsonCorrelation(List<Map<String, String>> rows, String x, String y) {
        List<Double> xs = new ArrayList<>(), ys = new ArrayList<>();
        for (Map<String, String> row : rows) {
            Double a = parseDouble(row.get(x)), b = parseDouble(row.get(y));
            if (a != null && b != null) { xs.add(a); ys.add(b); }
        }
        double mx = xs.stream().mapToDouble(Double::doubleValue).average().orElse(0);
        double my = ys.stream().mapToDouble(Double::doubleValue).average().orElse(0);
        double numerator = 0, dx = 0, dy = 0;
        for (int i = 0; i < xs.size(); i++) {
            double ax = xs.get(i) - mx, by = ys.get(i) - my;
            numerator += ax * by; dx += ax * ax; dy += by * by;
        }
        double r = (dx == 0 || dy == 0) ? Double.NaN : numerator / Math.sqrt(dx * dy);
        System.out.printf("%nPearson correlation (%s vs %s): %.3f%n", x, y, r);
    }

    private static void createBarChart(List<Map<String, String>> rows, String groupCol, String metric,
                                       String title, String xTitle, String yTitle, String output) throws IOException {
        Map<String, List<Double>> groups = new LinkedHashMap<>();
        for (Map<String, String> row : rows) {
            Double value = parseDouble(row.get(metric));
            if (value != null)
                groups.computeIfAbsent(row.getOrDefault(groupCol, "Unknown"), k -> new ArrayList<>()).add(value);
        }
        List<String> labels = new ArrayList<>();
        List<Double> averages = new ArrayList<>();
        for (Map.Entry<String, List<Double>> e : groups.entrySet()) {
            labels.add(e.getKey());
            averages.add(e.getValue().stream().mapToDouble(Double::doubleValue).average().orElse(0));
        }
        CategoryChart chart = new CategoryChartBuilder().width(1000).height(600)
                .title(title).xAxisTitle(xTitle).yAxisTitle(yTitle).build();
        chart.getStyler().setLegendVisible(false);
        chart.getStyler().setHasAnnotations(true);
        chart.addSeries(metric, labels, averages);
        BitmapEncoder.saveBitmap(chart, output, BitmapEncoder.BitmapFormat.PNG);
    }

    private static void createHistogram(List<Map<String, String>> rows, String column,
                                        String title, String xTitle, String yTitle, String output) throws IOException {
        List<Double> values = numericValues(rows, column);
        if (values.isEmpty()) return;
        Histogram histogram = new Histogram(values, 10, 0, 100);
        XYChart chart = new XYChartBuilder().width(1000).height(600)
                .title(title).xAxisTitle(xTitle).yAxisTitle(yTitle).build();
        chart.getStyler().setLegendVisible(false);
        chart.addSeries("Students", histogram.getxAxisData(), histogram.getyAxisData());
        BitmapEncoder.saveBitmap(chart, output, BitmapEncoder.BitmapFormat.PNG);
    }

    private static List<Double> numericValues(List<Map<String, String>> rows, String column) {
        List<Double> values = new ArrayList<>();
        for (Map<String, String> row : rows) {
            Double value = parseDouble(row.get(column));
            if (value != null) values.add(value);
        }
        return values;
    }

    private static Double parseDouble(String value) {
        if (value == null || value.isBlank()) return null;
        try { return Double.parseDouble(value.trim()); }
        catch (NumberFormatException ex) { return null; }
    }

    private static void writeCleanedCsv(List<Map<String, String>> rows, Path output) throws IOException {
        if (rows.isEmpty()) return;
        List<String> headers = new ArrayList<>(rows.get(0).keySet());
        try (BufferedWriter writer = Files.newBufferedWriter(output, StandardCharsets.UTF_8)) {
            writer.write(String.join(",", headers));
            writer.newLine();
            for (Map<String, String> row : rows) {
                List<String> values = new ArrayList<>();
                for (String header : headers) {
                    String value = row.getOrDefault(header, "");
                    values.add("\"" + value.replace("\"", "\"\"") + "\"");
                }
                writer.write(String.join(",", values));
                writer.newLine();
            }
        }
    }
}
