package org.example;

import java.util.Arrays;

/** Terminal adapter. Other callers can use AgentService directly. */
public class Main {
    public static void main(String[] args) {
        AgentMode mode = AgentMode.AUTO;
        if (args.length > 0) {
            mode = switch (args[0]) {
                case "--browser" -> AgentMode.BROWSER;
                case "--desktop" -> AgentMode.DESKTOP;
                default -> AgentMode.AUTO;
            };
        }
        if (mode != AgentMode.AUTO) args = Arrays.copyOfRange(args, 1, args.length);

        String task = String.join(" ", args).strip();
        if (task.isEmpty() && mode == AgentMode.AUTO) {
            task = "Such die nächste Bahnverbindung von Düsseldorf nach Köln und speichere die Abfahrtszeit in abfahrt.txt.";
        }

        AgentService agent = new AgentService(System.out::println);
        Runtime.getRuntime().addShutdownHook(new Thread(agent::stop));
        AgentLoop.Result result = agent.run(task, mode);
        if (result.status() != AgentLoop.Status.VERIFIED) {
            System.err.println(result.status() + " · " + result.message().replaceAll("\\p{Cntrl}", " "));
            System.exit(1);
        }
    }
}
