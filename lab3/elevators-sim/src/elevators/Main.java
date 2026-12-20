package elevators;

import elevators.config.SimulationConfig;
import elevators.core.Simulation;

import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public final class Main {

    public static void main(String[] args) throws Exception {
        Scanner sc = new Scanner(System.in);

        int floors = readInt(sc, "Этажей (N): ", 2);
        int lifts = readInt(sc, "Лифтов (M): ", 1);

        List<Integer> capacities = new ArrayList<>();
        for (int i = 1; i <= lifts; i++) {
            capacities.add(readInt(sc, String.format("Грузоподъёмность лифта %d (кг): ", i), 1));
        }

        int total = readInt(sc, "Всего пассажиров: ", 1);
        int minI = readInt(sc, "Мин. интервал (мс): ", 0);
        int maxI = readInt(sc, "Макс. интервал (мс): ", minI);
        double lobby = readDouble(sc, "Вероятность вызова с 1 этажа (0..1): ", 0, 1);
        int minW = readInt(sc, "Мин. вес (кг): ", 1);
        int maxW = readInt(sc, "Макс. вес (кг): ", minW);
        long seed = readLong(sc, "Seed (число): ");
        int doorMs = readInt(sc, "Время открытия дверей (мс): ", 0);
        int floorMs = readInt(sc, "Время проезда этажа (мс): ", 1);

        SimulationConfig cfg = new SimulationConfig(floors, total, minI, maxI, lobby,
                minW, maxW, seed, doorMs, floorMs, capacities);

        new Simulation(cfg).run();
    }

    private static int readInt(Scanner sc, String prompt, int min) {
        while (true) {
            System.out.print(prompt);
            try {
                int v = Integer.parseInt(sc.nextLine().trim());
                if (v < min) {
                    System.out.println("Ожидается число >= " + min);
                    continue;
                }
                return v;
            } catch (NumberFormatException e) {
                System.out.println("Некорректный ввод, попробуйте ещё раз.");
            }
        }
    }

    private static double readDouble(Scanner sc, String prompt, double min, double max) {
        while (true) {
            System.out.print(prompt);
            try {
                double v = Double.parseDouble(sc.nextLine().trim());
                if (v < min || v > max) {
                    System.out.printf("Ожидается число в [%.1f, %.1f]%n", min, max);
                    continue;
                }
                return v;
            } catch (NumberFormatException e) {
                System.out.println("Некорректный ввод, попробуйте ещё раз.");
            }
        }
    }

    private static long readLong(Scanner sc, String prompt) {
        while (true) {
            System.out.print(prompt);
            try {
                return Long.parseLong(sc.nextLine().trim());
            } catch (NumberFormatException e) {
                System.out.println("Некорректный ввод, попробуйте ещё раз.");
            }
        }
    }
}