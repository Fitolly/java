import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

public class JsonService {

    private static final Map<String, String> KEY_DESCRIPTIONS = new LinkedHashMap<>();

    static {
        KEY_DESCRIPTIONS.put("gradeBooks", "Grade books list");
        KEY_DESCRIPTIONS.put("studentName", "Student full name");
        KEY_DESCRIPTIONS.put("course", "Course number (1-6)");
        KEY_DESCRIPTIONS.put("group", "Group code");
        KEY_DESCRIPTIONS.put("sessions", "Sessions list");
        KEY_DESCRIPTIONS.put("sessionNumber", "Session number (1-9)");
        KEY_DESCRIPTIONS.put("records", "Subject records");
        KEY_DESCRIPTIONS.put("subjectName", "Subject name");
        KEY_DESCRIPTIONS.put("grade", "Grade (1-10) or credit status (0/1)");
        KEY_DESCRIPTIONS.put("isExam", "Is exam (true) or credit (false)");
    }

    public String serializeGradeBooks(List<GradeBook> gradeBooks) {
        if (gradeBooks == null) {
            throw new IllegalArgumentException("GradeBooks list cannot be null.");
        }

        JSONArray booksArray = new JSONArray();
        for (GradeBook gb : gradeBooks) {
            JSONObject bookObj = new JSONObject();
            bookObj.put("studentName", gb.getStudentName());
            bookObj.put("course", gb.getCourse());
            bookObj.put("group", gb.getGroup());

            JSONArray sessionsArray = new JSONArray();
            for (GradeBook.Session session : gb.getSessions()) {
                JSONObject sessionObj = new JSONObject();
                sessionObj.put("sessionNumber", session.getSessionNumber());

                JSONArray recordsArray = new JSONArray();
                for (GradeBook.ExamRecord record : session.getRecords()) {
                    JSONObject recordObj = new JSONObject();
                    recordObj.put("subjectName", record.getSubjectName());
                    recordObj.put("grade", record.getGrade());
                    recordObj.put("isExam", record.isExam());
                    recordsArray.put(recordObj);
                }

                sessionObj.put("records", recordsArray);
                sessionsArray.put(sessionObj);
            }

            bookObj.put("sessions", sessionsArray);
            booksArray.put(bookObj);
        }

        JSONObject root = new JSONObject();
        root.put("gradeBooks", booksArray);
        return root.toString(2);
    }

    public String createSchemaJson() {
        JSONObject recordProps = new JSONObject()
                .put("subjectName", new JSONObject().put("type", "string").put("minLength", 1))
                .put("grade", new JSONObject().put("type", "integer").put("minimum", 0).put("maximum", 10))
                .put("isExam", new JSONObject().put("type", "boolean"));

        JSONObject recordSchema = new JSONObject()
                .put("type", "object")
                .put("required", new JSONArray(List.of("subjectName", "grade", "isExam")))
                .put("additionalProperties", false)
                .put("properties", recordProps);

        JSONObject sessionProps = new JSONObject()
                .put("sessionNumber", new JSONObject().put("type", "integer").put("minimum", 1).put("maximum", 9))
                .put("records", new JSONObject().put("type", "array").put("items", recordSchema));

        JSONObject sessionSchema = new JSONObject()
                .put("type", "object")
                .put("required", new JSONArray(List.of("sessionNumber", "records")))
                .put("additionalProperties", false)
                .put("properties", sessionProps);

        JSONObject bookProps = new JSONObject()
                .put("studentName", new JSONObject().put("type", "string").put("minLength", 1))
                .put("course", new JSONObject().put("type", "integer").put("minimum", 1).put("maximum", 6))
                .put("group", new JSONObject().put("type", "string").put("minLength", 1))
                .put("sessions", new JSONObject().put("type", "array").put("items", sessionSchema));

        JSONObject bookSchema = new JSONObject()
                .put("type", "object")
                .put("required", new JSONArray(List.of("studentName", "course", "group", "sessions")))
                .put("additionalProperties", false)
                .put("properties", bookProps);

        JSONObject rootProps = new JSONObject()
                .put("gradeBooks", new JSONObject().put("type", "array").put("items", bookSchema));

        JSONObject rootSchema = new JSONObject()
                .put("$schema", "http://json-schema.org/draft-07/schema#")
                .put("type", "object")
                .put("required", new JSONArray(List.of("gradeBooks")))
                .put("additionalProperties", false)
                .put("properties", rootProps);

        return rootSchema.toString(2);
    }

    public void saveToFile(String fileName, String content) throws IOException {
        if (fileName == null || fileName.trim().isEmpty()) {
            throw new IllegalArgumentException("File name cannot be empty.");
        }
        Files.writeString(Path.of(fileName), content, StandardCharsets.UTF_8);
    }

    public String readFromFile(String fileName) throws IOException {
        if (fileName == null || fileName.trim().isEmpty()) {
            throw new IllegalArgumentException("File name cannot be empty.");
        }
        return Files.readString(Path.of(fileName), StandardCharsets.UTF_8);
    }

    public List<String> validateAgainstSchema(String jsonText) {
        List<String> errors = new ArrayList<>();
        if (jsonText == null || jsonText.trim().isEmpty()) {
            errors.add("JSON content is empty.");
            return errors;
        }

        JSONObject root;
        try {
            root = new JSONObject(new JSONTokener(jsonText));
        } catch (JSONException e) {
            errors.add("Malformed JSON syntax: " + e.getMessage());
            return errors;
        }

        if (!root.has("gradeBooks")) {
            errors.add("Missing required root property 'gradeBooks'.");
            return errors;
        }

        Object booksRaw = root.get("gradeBooks");
        if (!(booksRaw instanceof JSONArray booksArray)) {
            errors.add("Property 'gradeBooks' must be an array.");
            return errors;
        }

        for (int i = 0; i < booksArray.length(); i++) {
            String bookPath = "gradeBooks[" + i + "]";
            Object item = booksArray.get(i);
            if (!(item instanceof JSONObject book)) {
                errors.add(bookPath + " must be an object.");
                continue;
            }

            validateNonEmptyString(book, "studentName", bookPath, errors);
            validateIntRange(book, "course", 1, 6, bookPath, errors);
            validateNonEmptyString(book, "group", bookPath, errors);

            if (!book.has("sessions") || !(book.get("sessions") instanceof JSONArray sessions)) {
                errors.add(bookPath + ".sessions must be an array.");
                continue;
            }

            for (int j = 0; j < sessions.length(); j++) {
                String sessionPath = bookPath + ".sessions[" + j + "]";
                Object sItem = sessions.get(j);
                if (!(sItem instanceof JSONObject session)) {
                    errors.add(sessionPath + " must be an object.");
                    continue;
                }

                validateIntRange(session, "sessionNumber", 1, 9, sessionPath, errors);

                if (!session.has("records") || !(session.get("records") instanceof JSONArray records)) {
                    errors.add(sessionPath + ".records must be an array.");
                    continue;
                }

                for (int k = 0; k < records.length(); k++) {
                    String recPath = sessionPath + ".records[" + k + "]";
                    Object rItem = records.get(k);
                    if (!(rItem instanceof JSONObject rec)) {
                        errors.add(recPath + " must be an object.");
                        continue;
                    }

                    validateNonEmptyString(rec, "subjectName", recPath, errors);
                    validateIntRange(rec, "grade", 0, 10, recPath, errors);

                    if (!rec.has("isExam") || !(rec.get("isExam") instanceof Boolean)) {
                        errors.add(recPath + ".isExam must be a boolean.");
                    } else {
                        boolean isExam = rec.getBoolean("isExam");
                        if (rec.has("grade") && rec.get("grade") instanceof Integer grade) {
                            if (isExam && (grade < 1 || grade > 10)) {
                                errors.add(recPath + ".grade must be between 1 and 10 for an exam, got " + grade + ".");
                            }
                            if (!isExam && (grade != 0 && grade != 1)) {
                                errors.add(recPath + ".grade must be 0 or 1 for a credit, got " + grade + ".");
                            }
                        }
                    }
                }
            }
        }

        return errors;
    }

    private void validateNonEmptyString(JSONObject obj, String key, String path, List<String> errors) {
        if (!obj.has(key) || !(obj.get(key) instanceof String str) || str.trim().isEmpty()) {
            errors.add(path + "." + key + " must be a non-empty string.");
        }
    }

    private void validateIntRange(JSONObject obj, String key, int min, int max, String path, List<String> errors) {
        if (!obj.has(key) || !(obj.get(key) instanceof Integer val) || obj.get(key) instanceof Boolean) {
            errors.add(path + "." + key + " must be an integer.");
            return;
        }
        if (val < min || val > max) {
            errors.add(path + "." + key + " must be between " + min + " and " + max + ", got " + val + ".");
        }
    }

    public void printWithDescriptions(String jsonText) {
        JSONObject root = new JSONObject(new JSONTokener(jsonText));
        printNode(root, 0);
    }

    private void printNode(Object node, int indent) {
        String pad = "  ".repeat(indent);
        if (node instanceof JSONObject obj) {
            for (String key : obj.keySet()) {
                String label = KEY_DESCRIPTIONS.getOrDefault(key, key);
                Object value = obj.get(key);
                if (value instanceof JSONObject || value instanceof JSONArray) {
                    System.out.println(pad + label + ":");
                    printNode(value, indent + 1);
                } else {
                    System.out.println(pad + label + ": " + value);
                }
            }
        } else if (node instanceof JSONArray arr) {
            for (int i = 0; i < arr.length(); i++) {
                System.out.println(pad + "- Item " + (i + 1));
                printNode(arr.get(i), indent + 1);
            }
        } else {
            System.out.println(pad + node);
        }
    }

    public String createInvalidCopy(String validJsonText) {
        JSONObject copy = new JSONObject(new JSONTokener(validJsonText));
        JSONArray books = copy.optJSONArray("gradeBooks");
        if (books != null && !books.isEmpty()) {
            JSONObject firstBook = books.getJSONObject(0);
            firstBook.put("course", 15);
            JSONArray sessions = firstBook.optJSONArray("sessions");
            if (sessions != null && !sessions.isEmpty()) {
                JSONObject firstSession = sessions.getJSONObject(0);
                firstSession.put("sessionNumber", 12);
                JSONArray records = firstSession.optJSONArray("records");
                if (records != null && !records.isEmpty()) {
                    records.getJSONObject(0).put("grade", 25);
                }
            }
        }
        return copy.toString(2);
    }
}