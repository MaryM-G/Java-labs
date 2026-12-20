package elevators.stats;

import elevators.config.SimulationConfig;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public final class ReportWriter {
    private ReportWriter() {}

    public static void write(SimulationConfig cfg, Statistics stats) {
        String report = buildReport(cfg, stats);
        System.out.println(report);
        Path path = Paths.get("report.txt");
        try {
            Files.writeString(path, report, StandardCharsets.UTF_8);
            System.out.println("Отчёт сохранён: " + path.toAbsolutePath());
        } catch (IOException e) {
            System.err.println("Не удалось записать report.txt: " + e.getMessage());
        }
    }

    private static String buildReport(SimulationConfig cfg, Statistics stats) {
        StringBuilder sb = new StringBuilder();
        String nl = System.lineSeparator();
        sb.append("Этажей: ").append(cfg.floors).append(nl);
        sb.append("Лифтов: ").append(cfg.elevatorCapacitiesKg.size()).append(nl);
        sb.append("Пассажиров сгенерировано: ").append(stats.generated()).append(nl);
        sb.append("Пассажиров доставлено: ").append(stats.delivered()).append(nl);
        sb.append(String.format("Среднее ожидание: %.1f мс%n", stats.avgWaitMs()));
        sb.append("Макс. ожидание: ").append(stats.maxWaitMs()).append(" мс").append(nl);
        sb.append(String.format("Среднее время в пути: %.1f мс%n", stats.avgTravelMs()));
        sb.append("Макс. время в пути: ").append(stats.maxTravelMs()).append(" мс").append(nl);
        sb.append("Перемещений лифтов: ").append(stats.moves()).append(nl);
        sb.append("Событий перегруза: ").append(stats.overloadEvents()).append(nl);
        return sb.toString();
    }
}