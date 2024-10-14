import java.io.IOException;
import java.util.List;

public class Main {
    public static void main(String[] args) {
        String inputFileName = "fin.txt";
        String outputFile1 = "fout1.txt";
        String outputFile2 = "fout2.txt";
        String jsonFileName = "gradebooks.json";
        String schemaFileName = "gradebook.schema.json";
        String invalidJsonFileName = "gradebooks_invalid.json";

        JsonService jsonService = new JsonService();

        try {
            System.out.println("Reading input data from " + inputFileName);
            List<GradeBook> gradeBooks = GradeBookManager.readGradeBooksFromFile(inputFileName);

            GradeBookManager.writeHonorStudentsToFile(gradeBooks, outputFile1);
            GradeBookManager.writePassingStudentsToFile(gradeBooks, outputFile2);

            String serializedJson = jsonService.serializeGradeBooks(gradeBooks);
            jsonService.saveToFile(jsonFileName, serializedJson);
            System.out.println("Serialized JSON saved to " + jsonFileName);

            String schemaJson = jsonService.createSchemaJson();
            jsonService.saveToFile(schemaFileName, schemaJson);
            System.out.println("JSON schema saved to " + schemaFileName);

            String loadedJson = jsonService.readFromFile(jsonFileName);
            List<String> validErrors = jsonService.validateAgainstSchema(loadedJson);
            if (validErrors.isEmpty()) {
                System.out.println("JSON validation passed against schema.");
                System.out.println("Readable JSON contents:");
                jsonService.printWithDescriptions(loadedJson);
            } else {
                System.out.println("JSON validation failed:");
                for (String err : validErrors) {
                    System.out.println("  - " + err);
                }
            }

            String invalidJson = jsonService.createInvalidCopy(loadedJson);
            jsonService.saveToFile(invalidJsonFileName, invalidJson);
            System.out.println("Invalid JSON copy saved to " + invalidJsonFileName);

            String loadedInvalidJson = jsonService.readFromFile(invalidJsonFileName);
            List<String> invalidErrors = jsonService.validateAgainstSchema(loadedInvalidJson);
            if (invalidErrors.isEmpty()) {
                System.out.println("Unexpected: invalid JSON passed validation.");
            } else {
                System.out.println("Schema violation detected in " + invalidJsonFileName + ":");
                for (String err : invalidErrors) {
                    System.out.println("  - " + err);
                }
            }

        } catch (IOException e) {
            System.err.println("File I/O error occurred: " + e.getMessage());
        } catch (IllegalArgumentException e) {
            System.err.println("Data format error: " + e.getMessage());
        } catch (IllegalStateException e) {
            System.err.println("Invalid state: " + e.getMessage());
        } catch (Exception e) {
            System.err.println("Unexpected error: " + e.getMessage());
        }
    }
}