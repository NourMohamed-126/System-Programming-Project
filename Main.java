
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public class Main {

    public static void main(String[] args) {

        String inputFile ="C:\\Users\\Hanin\\Downloads\\TESTFW.txt";        try {

            // Step 1: Create required objects
            AssemblyReader reader = new AssemblyReader();

            Rearrangement rearrangement = new Rearrangement();

            // Step 2: Run Pass One
            PassOne passOne = new PassOne(
                    reader,
                    rearrangement
            );

            PassOneResult passOneResult =
                    passOne.run(inputFile);

            // Step 3: Save rearranged source
            rearrangement.saveRearrangedFile(
                    "TESTFW_rearranged.txt"
            );

            // Step 4: Generate Object Program
            ObjectProgramGenerator generator =
                    new ObjectProgramGenerator(passOneResult);

            List<String> objectProgram =
                    generator.generate();

            // Step 5: Save Object Program
            Files.write(
                    Path.of("TESTFW_obj.txt"),
                    objectProgram
            );

            // Step 6: Save Trace File
            StringBuilder trace = new StringBuilder();

            trace.append(
                    rearrangement.getTraceReport()
            );

            trace.append("\n--- PASS ONE ERRORS ---\n");

            for (String error : passOneResult.getErrors()) {
                trace.append(error).append("\n");
            }

            trace.append("\n--- OBJECT CODE ERRORS ---\n");

            for (String error : generator.getErrors()) {
                trace.append(error).append("\n");
            }

            Files.writeString(
                    Path.of("TESTFW_trace.txt"),
                    trace.toString()
            );

            // Step 7: Display results
            System.out.println(
                    "Assembly completed."
            );

            System.out.println(
                    "Generated files:"
            );

            System.out.println(
                    "1. TESTFW_rearranged.txt"
            );

            System.out.println(
                    "2. TESTFW_obj.txt"
            );

            System.out.println(
                    "3. TESTFW_trace.txt"
            );

            if (!passOneResult.getErrors().isEmpty()
                    || !generator.getErrors().isEmpty()) {

                System.out.println(
                        "\nAssembly completed with errors."
                );

            } else {

                System.out.println(
                        "\nNo errors reported."
                );
            }

        } catch (IOException | RuntimeException e) {

            System.out.println(
                    "Assembly failed: " + e.getMessage()
            );

            e.printStackTrace();
        }
    }
}
