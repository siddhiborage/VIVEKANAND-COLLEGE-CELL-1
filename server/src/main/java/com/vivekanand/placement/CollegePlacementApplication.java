package com.vivekanand.placement;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.io.IOException;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@SpringBootApplication
public class CollegePlacementApplication {

    public static void main(String[] args) {
        SpringApplication.run(CollegePlacementApplication.class, args);
    }

    @Bean
    public WebMvcConfigurer webMvcConfigurer() {
        return new WebMvcConfigurer() {

            @Override
            public void addCorsMappings(CorsRegistry registry) {
                registry.addMapping("/**")
                        .allowedOrigins("*")
                        .allowedMethods("*")
                        .allowedHeaders("*");
            }

            @Override
            public void addResourceHandlers(ResourceHandlerRegistry registry) {
                registry.addResourceHandler("/uploads/**")
                        .addResourceLocations("file:uploads/");
            }
        };
    }
}

@RestController
@RequestMapping("/api")
class PlacementController {

    private final JdbcTemplate db;

    private static final String UPLOAD_DIR = "uploads/";

    PlacementController(JdbcTemplate db) {
        this.db = db;
    }

    // =========================================================
    // HEALTH
    // =========================================================

    @GetMapping("/health")
    public Map<String, Object> health() {

        Map<String, Object> response = new HashMap<>();

        try {

            Integer result =
                    db.queryForObject(
                            "SELECT 1",
                            Integer.class
                    );

            response.put("status", "ok");

            response.put(
                    "message",
                    "VIVEKANAND COLLEGE PLACEMENT CELL backend is running"
            );

            response.put(
                    "database",
                    result != null ? "connected" : "error"
            );

        } catch (Exception e) {

            response.put("status", "error");
            response.put("message", e.getMessage());
            response.put("database", "disconnected");
        }

        return response;
    }

    // =========================================================
    // PASSWORD HASHING
    // =========================================================

    private String hashPassword(String password) {

        try {

            MessageDigest md =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash =
                    md.digest(password.getBytes(StandardCharsets.UTF_8));

            StringBuilder hex =
                    new StringBuilder();

            for (byte b : hash) {

                hex.append(
                        String.format("%02x", b)
                );
            }

            return hex.toString();

        } catch (NoSuchAlgorithmException e) {

            throw new RuntimeException(
                    "Password hashing error"
            );
        }
    }

    // =========================================================
    // STUDENT ID GENERATOR
    // =========================================================

  private String nextStudentId() {

    Integer maxId = db.queryForObject(
        "SELECT COALESCE(MAX(CAST(SUBSTRING(student_id, 4) AS UNSIGNED)), 0) FROM students",
        Integer.class
    );

    int next = (maxId == null ? 1 : maxId + 1);

    return String.format("STU%05d", next);
}

    // =========================================================
    // ADMIN ID GENERATOR
    // =========================================================

    private String nextAdminId() {

        Integer maxId =
                db.queryForObject(
                        "SELECT COALESCE(MAX(id), 0) FROM admins",
                        Integer.class
                );

        int next =
                (maxId == null ? 1 : maxId + 1);

        return String.format(
                "ADM%03d",
                next
        );
    }

    // =========================================================
    // STUDENT REGISTRATION
    // =========================================================

    @PostMapping("/auth/student-register")
    public Map<String, Object> studentRegister(
            @RequestBody Map<String, Object> body) {

        try {

            String fullName = value(body, "fullName");
            String email = value(body, "email");
            String username = value(body, "username");
            String password = value(body, "password");
            String mobile = value(body, "mobile");
            String course = value(body, "course");
            String department = value(body, "department");

            if (fullName.isBlank()
                    || email.isBlank()
                    || username.isBlank()
                    || password.isBlank()
                    || mobile.isBlank()
                    || course.isBlank()
                    || department.isBlank()) {

                return error(
                        "All student registration fields are required"
                );
            }

            if (!mobile.matches("\\d{10,15}")) {

                return error(
                        "Mobile number must contain 10 to 15 digits"
                );
            }

            if (password.length() < 6) {

                return error(
                        "Password must contain at least 6 characters"
                );
            }

            Integer emailCount =
                    db.queryForObject(
                            "SELECT COUNT(*) FROM students WHERE email = ?",
                            Integer.class,
                            email
                    );

            if (emailCount != null && emailCount > 0) {
                return error("Email already registered");
            }

            Integer usernameCount =
                    db.queryForObject(
                            "SELECT COUNT(*) FROM students WHERE username = ?",
                            Integer.class,
                            username
                    );

            if (usernameCount != null && usernameCount > 0) {
                return error("Username already registered");
            }

            Integer mobileCount =
                    db.queryForObject(
                            "SELECT COUNT(*) FROM students WHERE mobile = ?",
                            Integer.class,
                            mobile
                    );

            if (mobileCount != null && mobileCount > 0) {
                return error("Mobile number already registered");
            }

            String studentId = nextStudentId();

            // Store the student's entered password as plain text.
            // WARNING: Plain-text password storage is unsafe for real user accounts.
            String storedPassword = password;

            db.update(
                    """
                    INSERT INTO students
                    (
                        student_id,
                        fullName,
                        email,
                        username,
                        passwordHash,
                        mobile,
                        course,
                        department
                    )
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    studentId,
                    fullName,
                    email,
                    username,
                    storedPassword,
                    mobile,
                    course,
                    department
            );

            Integer id =
                    db.queryForObject(
                            "SELECT id FROM students WHERE username = ?",
                            Integer.class,
                            username
                    );

            Map<String, Object> student =
                    new HashMap<>();

            student.put("id", id);
            student.put("student_id", studentId);
            student.put("studentId", studentId);
            student.put("fullName", fullName);
            student.put("email", email);
            student.put("username", username);
            student.put("mobile", mobile);
            student.put("course", course);
            student.put("department", department);

            Map<String, Object> response =
                    new HashMap<>();

            response.put("status", "success");

            response.put(
                    "message",
                    "Student registered successfully"
            );

            response.put("student", student);

            return response;

        } catch (Exception e) {

            return error(
                    "Student registration failed: "
                            + e.getMessage()
            );
        }
    }

    // =========================================================
    // STUDENT LOGIN
    // =========================================================

    @PostMapping("/auth/student-login")
    public Map<String, Object> studentLogin(
            @RequestBody Map<String, Object> body) {

        String username =
                value(body, "username");

        String password =
                value(body, "password");

        if (username.isBlank()
                || password.isBlank()) {

            return error(
                    "Username and password are required"
            );
        }

        // Read the stored value so both new plain-text records and
        // older SHA-256 records can continue to authenticate.
        List<Map<String, Object>> rows =
                db.queryForList(
                        """
                        SELECT
                            id,
                            student_id,
                            fullName,
                            email,
                            username,
                            mobile,
                            course,
                            department,
                            passwordHash
                        FROM students
                        WHERE username = ?
                        """,
                        username
                );

        if (rows.isEmpty()) {
            return error(
                    "Invalid student username or password"
            );
        }

        Map<String, Object> student = rows.get(0);
        String storedPassword = String.valueOf(student.get("passwordHash"));

        boolean plainTextMatch = storedPassword.equals(password);
        boolean legacyHashMatch = storedPassword.equals(hashPassword(password));

        if (!plainTextMatch && !legacyHashMatch) {
            return error(
                    "Invalid student username or password"
            );
        }

        // Convert an older SHA-256 student password to plain text after
        // that student successfully logs in, as requested.
        if (legacyHashMatch && !plainTextMatch) {
            db.update(
                    "UPDATE students SET passwordHash = ? WHERE id = ?",
                    password,
                    student.get("id")
            );
        }

        // Do not send the password field back to the browser.
        student.remove("passwordHash");

        Integer studentDbId =
                ((Number) student.get("id")).intValue();

        Object storedStudentId =
                student.get("student_id");

        String studentId;

        if (storedStudentId != null
                && !String.valueOf(storedStudentId).isBlank()) {

            studentId =
                    String.valueOf(storedStudentId);

        } else {

            studentId =
                    String.format(
                            "STU%03d",
                            studentDbId
                    );

            db.update(
                    "UPDATE students SET student_id = ? WHERE id = ?",
                    studentId,
                    studentDbId
            );
        }

        student.put("id", studentDbId);
        student.put("student_id", studentId);
        student.put("studentId", studentId);

        Map<String, Object> response =
                new HashMap<>();

        response.put("status", "success");

        response.put(
                "message",
                "Student login successful"
        );

        response.put("role", "student");
        response.put("user", student);

        return response;
    }

    // =========================================================
    // COMMON LOGIN
    // =========================================================

    @PostMapping("/auth/login")
    public Map<String, Object> login(
            @RequestBody Map<String, Object> body) {

        String username = value(body, "username");
        String password = value(body, "password");
        String role = value(body, "role");

        if (username.isBlank()
                || password.isBlank()
                || role.isBlank()) {

            return error(
                    "Username, password and role are required"
            );
        }

        if ("student".equalsIgnoreCase(role)) {
            return studentLogin(body);
        }

        if ("admin".equalsIgnoreCase(role)) {
            return adminLogin(body);
        }

        if ("company".equalsIgnoreCase(role)) {
            return companyLogin(body);
        }

        return error("Invalid role");
    }

    // =========================================================
    // GET ALL STUDENTS
    // =========================================================

    @GetMapping("/students")
    public List<Map<String, Object>> getStudents() {

        // A selection or an offer is not a final placement.
        // Only admin-confirmed placement details stored in students count.
        return db.queryForList(
                """
                SELECT
                    st.id,
                    st.student_id,
                    st.fullName,
                    st.email,
                    st.username,
                    st.mobile,
                    st.course,
                    st.department,
                    COALESCE(NULLIF(p.gender, ''), st.gender) AS gender,
                    st.dob,
                    st.address,
                    st.city,
                    st.state,
                    st.academicYear,
                    st.admissionYear,
                    st.graduationYear,
                    st.tenthPercentage,
                    st.twelfthPercentage,
                    COALESCE(p.cgpa, st.cgpa) AS cgpa,
                    st.skills,
                    st.resumeUrl,
                    st.profilePhoto,
                    st.placedCompany,
                    st.packageOffered,
                    CASE
                        WHEN st.placedCompany IS NOT NULL
                             AND TRIM(st.placedCompany) <> '' THEN 'Placed'
                        ELSE 'Not Placed'
                    END AS placementStatus,
                    st.createdAt,
                    st.updatedAt
                FROM students st
                LEFT JOIN student_profiles p
                    ON p.student_id = st.id
                ORDER BY st.id DESC
                """
        );
    }

    // =========================================================
    // GET SINGLE STUDENT
    // =========================================================

    @GetMapping("/students/{id}")
    public Map<String, Object> getStudent(@PathVariable int id) {

        List<Map<String, Object>> rows = db.queryForList(
                """
                SELECT
                    id,
                    student_id,
                    fullName,
                    email,
                    username,
                    mobile,
                    course,
                    department,
                    gender,
                    dob,
                    address,
                    city,
                    state,
                    academicYear,
                    admissionYear,
                    graduationYear,
                    tenthPercentage,
                    twelfthPercentage,
                    cgpa,
                    skills,
                    resumeUrl,
                    profilePhoto,
                    placedCompany,
                    packageOffered,
                    createdAt,
                    updatedAt
                FROM students
                WHERE id = ?
                """,
                id
        );

        if (rows.isEmpty()) {
            return error("Student not found");
        }

        Map<String, Object> student = rows.get(0);
        Object studentId = student.get("student_id");

        if (studentId == null || String.valueOf(studentId).isBlank()) {
            studentId = String.format("STU%03d", id);
        }

        student.put("student_id", studentId);
        student.put("studentId", studentId);

        Object placedCompany = student.get("placedCompany");
        String company = placedCompany == null ? "" : String.valueOf(placedCompany).trim();
        student.put("placementStatus", company.isBlank() ? "Not Placed" : "Placed");

        return student;
    }

    // =========================================================
    // DELETE STUDENT
    // =========================================================

    @DeleteMapping("/students/{id}")
    public Map<String, Object> deleteStudent(
            @PathVariable int id) {

        try {

            int affected =
                    db.update(
                            "DELETE FROM students WHERE id = ?",
                            id
                    );

            if (affected == 0) {
                return error("Student not found");
            }

            return success(
                    "Student deleted successfully"
            );

        } catch (Exception e) {

            return error(
                    "Student deletion failed: "
                            + e.getMessage()
            );
        }
    }

    // =========================================================
    // UPDATE STUDENT
    // =========================================================

    @PutMapping("/students/{id}")
    public Map<String, Object> updateStudent(
            @PathVariable int id,
            @RequestBody Map<String, Object> body) {

        String fullName = value(body, "fullName");
        String email = value(body, "email");
        String mobile = value(body, "mobile");
        String course = value(body, "course");
        String department = value(body, "department");

        String gender = value(body, "gender");
        String dob = value(body, "dob");
        String address = value(body, "address");
        String city = value(body, "city");
        String state = value(body, "state");
        String academicYear = value(body, "academicYear");
        String admissionYear = value(body, "admissionYear");
        String graduationYear = value(body, "graduationYear");
        String tenthPercentage = value(body, "tenthPercentage");
        String twelfthPercentage = value(body, "twelfthPercentage");
        String cgpa = value(body, "cgpa");
        String skills = value(body, "skills");
        String placedCompany = value(body, "placedCompany");
        String packageOffered = value(body, "packageOffered");

        if (fullName.isBlank()
                || email.isBlank()
                || mobile.isBlank()
                || course.isBlank()
                || department.isBlank()) {

            return error(
                    "All required student fields are required"
            );
        }

        try {

            Date dobValue =
                    (dob.isBlank())
                            ? null
                            : Date.valueOf(dob);

            Double tenthValue =
                    (tenthPercentage.isBlank())
                            ? null
                            : Double.parseDouble(tenthPercentage);

            Double twelfthValue =
                    (twelfthPercentage.isBlank())
                            ? null
                            : Double.parseDouble(twelfthPercentage);

            Double cgpaValue =
                    (cgpa.isBlank())
                            ? null
                            : Double.parseDouble(cgpa);

            Double packageValue =
                    (packageOffered.isBlank())
                            ? null
                            : Double.parseDouble(packageOffered);

            int affected =
                    db.update(
                            """
                            UPDATE students
                            SET fullName = ?,
                                email = ?,
                                mobile = ?,
                                course = ?,
                                department = ?,
                                gender = ?,
                                dob = ?,
                                address = ?,
                                city = ?,
                                state = ?,
                                academicYear = ?,
                                admissionYear = ?,
                                graduationYear = ?,
                                tenthPercentage = ?,
                                twelfthPercentage = ?,
                                cgpa = ?,
                                skills = ?,
                                placedCompany = ?,
                                packageOffered = ?
                            WHERE id = ?
                            """,
                            fullName,
                            email,
                            mobile,
                            course,
                            department,
                            emptyToNull(gender),
                            dobValue,
                            emptyToNull(address),
                            emptyToNull(city),
                            emptyToNull(state),
                            emptyToNull(academicYear),
                            emptyToNull(admissionYear),
                            emptyToNull(graduationYear),
                            tenthValue,
                            twelfthValue,
                            cgpaValue,
                            emptyToNull(skills),
                            emptyToNull(placedCompany),
                            packageValue,
                            id
                    );

            if (affected == 0) {
                return error("Student not found");
            }

            return success(
                    "Student updated successfully"
            );

        } catch (IllegalArgumentException e) {

            return error(
                    "Invalid profile value: "
                            + e.getMessage()
            );

        } catch (Exception e) {

            return error(
                    "Student update failed: "
                            + e.getMessage()
            );
        }
    }


    // =========================================================
    // STUDENT PROFILE SAVE
    // =========================================================

    @PostMapping(
            value = "/students/{id}/profile",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public Map<String, Object> saveStudentProfile(
            @PathVariable int id,

            @RequestParam(required = false)
            String gender,

            @RequestParam(required = false)
            String dob,

            @RequestParam(required = false)
            String address,

            @RequestParam(required = false)
            String city,

            @RequestParam(required = false)
            String state,

            @RequestParam(required = false)
            String academicyear,

            @RequestParam(required = false)
            String graduationyear,

            @RequestParam(required = false)
            String admissionyear,

            @RequestParam(required = false)
            String tenthpercentage,

            @RequestParam(required = false)
            String twelthpercentage,

            @RequestParam(required = false)
            String skills,

            @RequestParam(required = false)
            String cgpa,

            @RequestParam(required = false)
            MultipartFile resume,

            @RequestParam(required = false)
            MultipartFile profilePhoto
    ) {

        try {

            Integer studentCount =
                    db.queryForObject(
                            "SELECT COUNT(*) FROM students WHERE id = ?",
                            Integer.class,
                            id
                    );

            if (studentCount == null
                    || studentCount == 0) {

                return error("Student not found");
            }

            String resumeUrl =
                    saveFile(
                            resume,
                            "resumes"
                    );

            String profilePhotoUrl =
                    saveFile(
                            profilePhoto,
                            "profile-photos"
                    );

            String oldResume = null;
            String oldPhoto = null;

            List<Map<String, Object>> oldProfile =
                    db.queryForList(
                            """
                            SELECT
                                resumeUrl,
                                profilePhoto
                            FROM student_profiles
                            WHERE student_id = ?
                            """,
                            id
                    );

            if (!oldProfile.isEmpty()) {

                oldResume =
                        (String) oldProfile
                                .get(0)
                                .get("resumeUrl");

                oldPhoto =
                        (String) oldProfile
                                .get(0)
                                .get("profilePhoto");
            }

            if (resumeUrl == null
                    || resumeUrl.isBlank()) {

                resumeUrl = oldResume;
            }

            if (profilePhotoUrl == null
                    || profilePhotoUrl.isBlank()) {

                profilePhotoUrl = oldPhoto;
            }

            if (resumeUrl == null) {
                resumeUrl = "";
            }

            if (profilePhotoUrl == null) {
                profilePhotoUrl = "";
            }

            Date profileDob =
                    (dob == null || dob.isBlank())
                            ? null
                            : Date.valueOf(dob);

            Double tenth =
                    (tenthpercentage == null
                            || tenthpercentage.isBlank())
                            ? null
                            : Double.parseDouble(
                                    tenthpercentage
                            );

            Double twelfth =
                    (twelthpercentage == null
                            || twelthpercentage.isBlank())
                            ? null
                            : Double.parseDouble(
                                    twelthpercentage
                            );

            Double studentCgpa =
                    (cgpa == null
                            || cgpa.isBlank())
                            ? null
                            : Double.parseDouble(cgpa);

            boolean exists =
                    !oldProfile.isEmpty();

            if (exists) {

                db.update(
                        """
                        UPDATE student_profiles
                        SET gender = ?,
                            dob = ?,
                            address = ?,
                            city = ?,
                            state = ?,
                            academicyear = ?,
                            graduationyear = ?,
                            admissionyear = ?,
                            tenthpercentage = ?,
                            twelthpercentage = ?,
                            skills = ?,
                            resumeUrl = ?,
                            profilePhoto = ?,
                            cgpa = ?
                        WHERE student_id = ?
                        """,
                        gender,
                        profileDob,
                        address,
                        city,
                        state,
                        academicyear,
                        graduationyear,
                        admissionyear,
                        tenth,
                        twelfth,
                        skills,
                        resumeUrl,
                        profilePhotoUrl,
                        studentCgpa,
                        id
                );

            } else {

                db.update(
                        """
                        INSERT INTO student_profiles
                        (
                            student_id,
                            gender,
                            dob,
                            address,
                            city,
                            state,
                            academicyear,
                            graduationyear,
                            admissionyear,
                            tenthpercentage,
                            twelthpercentage,
                            skills,
                            resumeUrl,
                            profilePhoto,
                            cgpa
                        )
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """,
                        id,
                        gender,
                        profileDob,
                        address,
                        city,
                        state,
                        academicyear,
                        graduationyear,
                        admissionyear,
                        tenth,
                        twelfth,
                        skills,
                        resumeUrl,
                        profilePhotoUrl,
                        studentCgpa
                );
            }

            db.update(
                    """
                    UPDATE students
                    SET gender = ?,
                        dob = ?,
                        address = ?,
                        city = ?,
                        state = ?,
                        academicYear = ?,
                        admissionYear = ?,
                        graduationYear = ?,
                        tenthPercentage = ?,
                        twelfthPercentage = ?,
                        cgpa = ?,
                        skills = ?,
                        resumeUrl = ?,
                        profilePhoto = ?
                    WHERE id = ?
                    """,
                    gender,
                    profileDob,
                    address,
                    city,
                    state,
                    academicyear,
                    admissionyear,
                    graduationyear,
                    tenth,
                    twelfth,
                    studentCgpa,
                    skills,
                    resumeUrl,
                    profilePhotoUrl,
                    id
            );

            return success(
                    "Student profile saved successfully"
            );

        } catch (Exception e) {

            return error(
                    "Profile save failed: "
                            + e.getMessage()
            );
        }
    }

    // =========================================================
    // GET STUDENT PROFILE
    // =========================================================

    @GetMapping("/students/{id}/profile")
    public Map<String, Object> getStudentProfile(
            @PathVariable int id) {

        List<Map<String, Object>> rows =
                db.queryForList(
                        """
                        SELECT
                            s.id,
                            s.student_id,
                            s.fullName,
                            s.email,
                            s.username,
                            s.mobile,
                            s.course,
                            s.department,
                            s.gender,
                            s.dob,
                            s.address,
                            s.city,
                            s.state,
                            s.academicYear,
                            s.graduationYear,
                            s.admissionYear,
                            s.tenthPercentage,
                            s.twelfthPercentage,
                            s.skills,
                            s.resumeUrl,
                            s.profilePhoto,
                            s.cgpa,
                            s.placedCompany,
                            s.packageOffered,

                            p.gender AS profileGender,
                            p.dob AS profileDob,
                            p.address AS profileAddress,
                            p.city AS profileCity,
                            p.state AS profileState,
                            p.academicyear AS profileAcademicYear,
                            p.graduationyear AS profileGraduationYear,
                            p.admissionyear AS profileAdmissionYear,
                            p.tenthpercentage AS profileTenthPercentage,
                            p.twelthpercentage AS profileTwelfthPercentage,
                            p.skills AS profileSkills,
                            p.resumeUrl AS profileResumeUrl,
                            p.profilePhoto AS profilePhotoUrl,
                            p.cgpa AS profileCgpa

                        FROM students s

                        LEFT JOIN student_profiles p
                            ON s.id = p.student_id

                        WHERE s.id = ?
                        """,
                        id
                );

        if (rows.isEmpty()) {
            return error("Student not found");
        }

        Map<String, Object> profile =
                rows.get(0);

        Object studentId =
                profile.get("student_id");

        if (studentId == null
                || String.valueOf(studentId).isBlank()) {

            studentId =
                    String.format(
                            "STU%03d",
                            id
                    );
        }

        profile.put("student_id", studentId);
        profile.put("studentId", studentId);

        if (profile.get("profileGender") != null)
            profile.put(
                    "gender",
                    profile.get("profileGender")
            );

        if (profile.get("profileDob") != null)
            profile.put(
                    "dob",
                    profile.get("profileDob")
            );

        if (profile.get("profileAddress") != null)
            profile.put(
                    "address",
                    profile.get("profileAddress")
            );

        if (profile.get("profileCity") != null)
            profile.put(
                    "city",
                    profile.get("profileCity")
            );

        if (profile.get("profileState") != null)
            profile.put(
                    "state",
                    profile.get("profileState")
            );

        if (profile.get("profileAcademicYear") != null)
            profile.put(
                    "academicYear",
                    profile.get("profileAcademicYear")
            );

        if (profile.get("profileGraduationYear") != null)
            profile.put(
                    "graduationYear",
                    profile.get("profileGraduationYear")
            );

        if (profile.get("profileAdmissionYear") != null)
            profile.put(
                    "admissionYear",
                    profile.get("profileAdmissionYear")
            );

        if (profile.get("profileTenthPercentage") != null)
            profile.put(
                    "tenthPercentage",
                    profile.get("profileTenthPercentage")
            );

        if (profile.get("profileTwelfthPercentage") != null)
            profile.put(
                    "twelfthPercentage",
                    profile.get("profileTwelfthPercentage")
            );

        if (profile.get("profileSkills") != null)
            profile.put(
                    "skills",
                    profile.get("profileSkills")
            );

        if (profile.get("profileResumeUrl") != null)
            profile.put(
                    "resumeUrl",
                    profile.get("profileResumeUrl")
            );

        if (profile.get("profilePhotoUrl") != null)
            profile.put(
                    "profilePhoto",
                    profile.get("profilePhotoUrl")
            );

        if (profile.get("profileCgpa") != null)
            profile.put(
                    "cgpa",
                    profile.get("profileCgpa")
            );

        return profile;
    }

    // =========================================================
    // FILE UPLOAD
    // =========================================================

    private String saveFile(
            MultipartFile file,
            String folder) throws IOException {
        if (file == null || file.isEmpty()) {
            return null;
        }

        Path directory =
                Paths.get(
                        UPLOAD_DIR,
                        folder
                );

        Files.createDirectories(directory);

        String originalName =
                file.getOriginalFilename();

        String extension = "";

        if (originalName != null
                && originalName.contains(".")) {

            extension =
                    originalName.substring(
                            originalName.lastIndexOf(".")
                    );
        }

        String fileName =
                UUID.randomUUID()
                        + extension;

        Path target =
                directory.resolve(fileName);

        Files.write(
                target,
                file.getBytes()
        );

        return "/uploads/"
                + folder
                + "/"
                + fileName;
    }

    // =========================================================
    // STUDENT PROFILE PHOTO UPLOAD
    // =========================================================

    @PostMapping(
            value = "/students/{id}/profile-photo",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public Map<String, Object> uploadStudentProfilePhoto(
            @PathVariable int id,
            @RequestParam("file") MultipartFile file) {

        try {
            if (file == null || file.isEmpty()) {
                return error("Please select a profile photo.");
            }

            Integer count = db.queryForObject(
                    "SELECT COUNT(*) FROM students WHERE id = ?",
                    Integer.class,
                    id
            );

            if (count == null || count == 0) {
                return error("Student not found.");
            }

            String photoUrl = saveFile(file, "profile-photos");

            db.update(
                    "UPDATE students SET profilePhoto = ? WHERE id = ?",
                    photoUrl,
                    id
            );

            db.update(
                    "UPDATE student_profiles SET profilePhoto = ? WHERE student_id = ?",
                    photoUrl,
                    id
            );

            Map<String, Object> response =
                    success("Profile photo uploaded successfully.");

            response.put("profilePhoto", photoUrl);

            return response;

        } catch (Exception e) {
            return error("Profile photo upload failed: " + e.getMessage());
        }
    }

    // =========================================================
    // STUDENT RESUME UPLOAD
    // =========================================================

    @PostMapping(
            value = "/students/{id}/resume",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public Map<String, Object> uploadStudentResume(
            @PathVariable int id,
            @RequestParam("file") MultipartFile file) {

        try {
            if (file == null || file.isEmpty()) {
                return error("Please select a resume.");
            }

            Integer count = db.queryForObject(
                    "SELECT COUNT(*) FROM students WHERE id = ?",
                    Integer.class,
                    id
            );

            if (count == null || count == 0) {
                return error("Student not found.");
            }

            String resumeUrl = saveFile(file, "resumes");

            db.update(
                    "UPDATE students SET resumeUrl = ? WHERE id = ?",
                    resumeUrl,
                    id
            );

            db.update(
                    "UPDATE student_profiles SET resumeUrl = ? WHERE student_id = ?",
                    resumeUrl,
                    id
            );

            Map<String, Object> response =
                    success("Resume uploaded successfully.");

            response.put("resumeUrl", resumeUrl);

            return response;

        } catch (Exception e) {
            return error("Resume upload failed: " + e.getMessage());
        }
    }

    // =========================================================
    // ADMIN REGISTRATION
    // =========================================================

    @PostMapping("/auth/admin-register")
    public Map<String, Object> adminRegister(
            @RequestBody Map<String, Object> body) {

        try {

            String fullName = value(body, "fullName");
            String email = value(body, "email");
            String username = value(body, "username");
            String password = value(body, "password");

            if (fullName.isBlank()
                    || email.isBlank()
                    || username.isBlank()
                    || password.isBlank()) {

                return error(
                        "All admin registration fields are required"
                );
            }

            if (password.length() < 6) {

                return error(
                        "Password must contain at least 6 characters"
                );
            }

            Integer count =
                    db.queryForObject(
                            """
                            SELECT COUNT(*)
                            FROM admins
                            WHERE email = ?
                               OR username = ?
                            """,
                            Integer.class,
                            email,
                            username
                    );

            if (count != null && count > 0) {

                return error(
                        "Admin email or username already exists"
                );
            }

            String adminId =
                    nextAdminId();

            db.update(
                    """
                    INSERT INTO admins
                    (
                        admin_id,
                        fullName,
                        email,
                        username,
                        passwordHash
                    )
                    VALUES (?, ?, ?, ?, ?)
                    """,
                    adminId,
                    fullName,
                    email,
                    username,
                    hashPassword(password)
            );

            Map<String, Object> admin =
                    new HashMap<>();

            admin.put("admin_id", adminId);
            admin.put("adminId", adminId);
            admin.put("fullName", fullName);
            admin.put("email", email);
            admin.put("username", username);

            Map<String, Object> response =
                    success(
                            "Admin registered successfully"
                    );

            response.put("admin", admin);

            return response;

        } catch (Exception e) {

            return error(
                    "Admin registration failed: "
                            + e.getMessage()
            );
        }
    }

    // =========================================================
    // ADMIN LOGIN
    // =========================================================

    @PostMapping("/auth/admin-login")
    public Map<String, Object> adminLogin(
            @RequestBody Map<String, Object> body) {

        String username =
                value(body, "username");

        String password =
                value(body, "password");

        if (username.isBlank()
                || password.isBlank()) {

            return error(
                    "Username and password are required"
            );
        }

        List<Map<String, Object>> rows =
                db.queryForList(
                        """
                        SELECT
                            id,
                            admin_id,
                            fullName,
                            email,
                            username
                        FROM admins
                        WHERE username = ?
                        AND passwordHash = ?
                        """,
                        username,
                        hashPassword(password)
                );

        if (rows.isEmpty()) {

            return error(
                    "Invalid admin username or password"
            );
        }

        Map<String, Object> admin =
                rows.get(0);

        Integer adminDbId =
                ((Number) admin.get("id")).intValue();

        Object storedAdminId =
                admin.get("admin_id");

        String adminId;

        if (storedAdminId != null
                && !String.valueOf(storedAdminId).isBlank()) {

            adminId =
                    String.valueOf(storedAdminId);

        } else {

            adminId =
                    String.format(
                            "ADM%03d",
                            adminDbId
                    );

            db.update(
                    "UPDATE admins SET admin_id = ? WHERE id = ?",
                    adminId,
                    adminDbId
            );
        }

        admin.put("id", adminDbId);
        admin.put("admin_id", adminId);
        admin.put("adminId", adminId);

        Map<String, Object> response =
                new HashMap<>();

        response.put("status", "success");

        response.put(
                "message",
                "Admin login successful"
        );

        response.put("role", "admin");
        response.put("user", admin);

        return response;
    }

    // =========================================================
    // ADMIN PROFILE - LOAD
    // =========================================================

    @GetMapping("/admin/profile/{id}")
    public Map<String, Object> getAdminProfile(
            @PathVariable int id) {

        try {
            List<Map<String, Object>> rows = db.queryForList(
                    """
                    SELECT id, admin_id, fullName, email, username
                    FROM admins
                    WHERE id = ?
                    """,
                    id
            );

            if (rows.isEmpty()) {
                return error("Admin profile not found");
            }

            Map<String, Object> response = success(
                    "Admin profile loaded successfully"
            );
            response.put("admin", rows.get(0));
            return response;

        } catch (Exception e) {
            return error("Unable to load admin profile: " + e.getMessage());
        }
    }

    // =========================================================
    // ADMIN PROFILE - UPDATE
    // =========================================================

    @PutMapping("/admin/profile/{id}")
    public Map<String, Object> updateAdminProfile(
            @PathVariable int id,
            @RequestBody Map<String, Object> body) {

        String fullName = value(body, "fullName");
        String email = value(body, "email");
        String username = value(body, "username");
        String currentPassword = value(body, "currentPassword");
        String newPassword = value(body, "newPassword");

        if (fullName.isBlank()
                || email.isBlank()
                || username.isBlank()
                || currentPassword.isBlank()) {
            return error("Full name, email, username and current password are required");
        }

        if (!email.matches("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) {
            return error("Please enter a valid email address");
        }

        if (!newPassword.isBlank() && newPassword.length() < 6) {
            return error("New password must contain at least 6 characters");
        }

        try {
            Integer adminCount = db.queryForObject(
                    "SELECT COUNT(*) FROM admins WHERE id = ? AND passwordHash = ?",
                    Integer.class,
                    id,
                    hashPassword(currentPassword)
            );

            if (adminCount == null || adminCount == 0) {
                return error("Current password is incorrect");
            }

            Integer duplicateCount = db.queryForObject(
                    """
                    SELECT COUNT(*)
                    FROM admins
                    WHERE id <> ?
                      AND (LOWER(email) = LOWER(?) OR LOWER(username) = LOWER(?))
                    """,
                    Integer.class,
                    id,
                    email,
                    username
            );

            if (duplicateCount != null && duplicateCount > 0) {
                return error("That email address or username is already used by another admin");
            }

            int updated;
            if (newPassword.isBlank()) {
                updated = db.update(
                        """
                        UPDATE admins
                        SET fullName = ?, email = ?, username = ?
                        WHERE id = ?
                        """,
                        fullName,
                        email,
                        username,
                        id
                );
            } else {
                updated = db.update(
                        """
                        UPDATE admins
                        SET fullName = ?, email = ?, username = ?, passwordHash = ?
                        WHERE id = ?
                        """,
                        fullName,
                        email,
                        username,
                        hashPassword(newPassword),
                        id
                );
            }

            if (updated == 0) {
                return error("Admin profile was not updated. Please check the admin account");
            }

            Map<String, Object> admin = db.queryForMap(
                    """
                    SELECT id, admin_id, fullName, email, username
                    FROM admins
                    WHERE id = ?
                    """,
                    id
            );

            Map<String, Object> response = success(
                    "Admin profile updated successfully"
            );
            response.put("admin", admin);
            return response;

        } catch (Exception e) {
            return error("Admin profile update failed: " + e.getMessage());
        }
    }

    // =========================================================
    // COMPANY REGISTRATION
    // =========================================================

    @PostMapping("/auth/company-register")
    @Transactional
    public Map<String, Object> companyRegister(
            @RequestBody Map<String, Object> body) {

        try {

            String companyName = value(body, "companyName");
            String email = value(body, "email");
            String phone = value(body, "phone");
            String website = value(body, "website");
            String type = value(body, "type");
            String industry = value(body, "industry");
            String location = value(body, "location");

            // The company registration form also creates the first HR login.
            String hrName = value(body, "hrName");
            if (hrName.isBlank()) {
                hrName = value(body, "fullName");
            }

            String hrEmail = value(body, "hrEmail");
            if (hrEmail.isBlank()) {
                // The current form has one company email field. Use it for
                // the first HR account unless a separate HR email is supplied.
                hrEmail = email;
            }

            String username = value(body, "username");
            String password = value(body, "password");

            if (companyName.isBlank()
                    || email.isBlank()
                    || phone.isBlank()
                    || type.isBlank()
                    || industry.isBlank()
                    || location.isBlank()
                    || hrName.isBlank()
                    || hrEmail.isBlank()
                    || username.isBlank()
                    || password.isBlank()) {

                return error(
                        "Please fill all required company and HR account fields."
                );
            }

            if (!email.matches("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
                    || !hrEmail.matches("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) {
                return error("Please enter a valid company and HR email address.");
            }

            if (!phone.matches("\\d{10,15}")) {
                return error("Mobile number must contain 10 to 15 digits.");
            }

            if (username.length() < 4) {
                return error("Username must contain at least 4 characters.");
            }

            if (password.length() < 6) {
                return error("Password must contain at least 6 characters.");
            }

            Integer companyCount = db.queryForObject(
                    """
                    SELECT COUNT(*)
                    FROM companies
                    WHERE LOWER(email) = LOWER(?)
                       OR LOWER(companyName) = LOWER(?)
                    """,
                    Integer.class,
                    email,
                    companyName
            );

            if (companyCount != null && companyCount > 0) {
                return error(
                        "A company with this email address or company name is already registered."
                );
            }

            Integer hrAccountCount = db.queryForObject(
                    """
                    SELECT COUNT(*)
                    FROM hr
                    WHERE LOWER(email) = LOWER(?)
                       OR LOWER(username) = LOWER(?)
                    """,
                    Integer.class,
                    hrEmail,
                    username
            );

            if (hrAccountCount != null && hrAccountCount > 0) {
                return error(
                        "This HR email address or username is already registered. Please use a different one."
                );
            }

            // Website is optional in the form. An empty string is stored
            // when the user does not provide a website.
            db.update(
                    """
                    INSERT INTO companies
                    (
                        companyName,
                        email,
                        phone,
                        website,
                        type,
                        industry,
                        location
                    )
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    """,
                    companyName,
                    email,
                    phone,
                    website,
                    type,
                    industry,
                    location
            );

            Integer companyId = db.queryForObject(
                    """
                    SELECT company_id
                    FROM companies
                    WHERE email = ?
                    ORDER BY company_id DESC
                    LIMIT 1
                    """,
                    Integer.class,
                    email
            );

            if (companyId == null || companyId <= 0) {
                throw new IllegalStateException(
                        "Company was inserted but its company ID could not be retrieved."
                );
            }

            // Create the HR account linked to the new company. The login
            // endpoint authenticates using this hr row and SHA-256 hash.
            db.update(
                    """
                    INSERT INTO hr
                    (
                        company_id,
                        fullName,
                        email,
                        username,
                        passwordHash
                    )
                    VALUES (?, ?, ?, ?, ?)
                    """,
                    companyId,
                    hrName,
                    hrEmail,
                    username,
                    hashPassword(password)
            );

            Integer hrId = db.queryForObject(
                    "SELECT hr_id FROM hr WHERE username = ?",
                    Integer.class,
                    username
            );

            Map<String, Object> company = new HashMap<>();
            company.put("company_id", companyId);
            company.put("companyId", companyId);
            company.put("id", companyId);
            company.put("companyName", companyName);
            company.put("email", email);
            company.put("phone", phone);
            company.put("website", website);
            company.put("type", type);
            company.put("industry", industry);
            company.put("location", location);

            Map<String, Object> hrUser = new HashMap<>();
            hrUser.put("hr_id", hrId);
            hrUser.put("hrId", hrId);
            hrUser.put("company_id", companyId);
            hrUser.put("companyId", companyId);
            hrUser.put("id", companyId);
            hrUser.put("fullName", hrName);
            hrUser.put("hrName", hrName);
            hrUser.put("email", hrEmail);
            hrUser.put("username", username);
            hrUser.put("role", "company");

            Map<String, Object> response = success(
                    "Company and HR login account registered successfully. You can now log in as Company."
            );
            response.put("company_id", companyId);
            response.put("companyId", companyId);
            response.put("id", companyId);
            response.put("company", company);
            response.put("hr", hrUser);
            response.put("user", hrUser);
            response.put("role", "company");

            return response;

        } catch (Exception e) {

            // If either insert fails, undo both inserts. We must not leave a
            // company row without its corresponding HR login account.
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            e.printStackTrace();

            return error(
                    "Company registration failed: "
                            + e.getMessage()
            );
        }
    }

    // =========================================================
    // HR REGISTRATION
    // =========================================================

    @PostMapping("/auth/hr-register")
    public Map<String, Object> hrRegister(
            @RequestBody Map<String, Object> body) {

        try {

            String companyIdText =
                    value(body, "company_id");

            String fullName =
                    value(body, "fullName");

            String email =
                    value(body, "email");

            String username =
                    value(body, "username");

            String password =
                    value(body, "password");

            if (companyIdText.isBlank()
                    || fullName.isBlank()
                    || email.isBlank()
                    || username.isBlank()
                    || password.isBlank()) {

                return error(
                        "Company ID, full name, email, username and password are required"
                );
            }

            Integer companyId;

            try {

                companyId =
                        Integer.parseInt(companyIdText);

            } catch (NumberFormatException e) {

                return error("Invalid company ID");
            }

            if (password.length() < 6) {

                return error(
                        "Password must contain at least 6 characters"
                );
            }

            Integer companyCount =
                    db.queryForObject(
                            "SELECT COUNT(*) FROM companies WHERE company_id = ?",
                            Integer.class,
                            companyId
                    );

            if (companyCount == null
                    || companyCount == 0) {

                return error("Company not found");
            }

            Integer accountCount =
                    db.queryForObject(
                            """
                            SELECT COUNT(*)
                            FROM hr
                            WHERE email = ?
                               OR username = ?
                            """,
                            Integer.class,
                            email,
                            username
                    );

            if (accountCount != null
                    && accountCount > 0) {

                return error(
                        "HR email or username already exists"
                );
            }

            db.update(
                    """
                    INSERT INTO hr
                    (
                        company_id,
                        fullName,
                        email,
                        username,
                        passwordHash
                    )
                    VALUES (?, ?, ?, ?, ?)
                    """,
                    companyId,
                    fullName,
                    email,
                    username,
                    hashPassword(password)
            );

            Integer hrId =
                    db.queryForObject(
                            "SELECT hr_id FROM hr WHERE username = ?",
                            Integer.class,
                            username
                    );

            Map<String, Object> hr =
                    new HashMap<>();

            hr.put("hr_id", hrId);
            hr.put("hrId", hrId);
            hr.put("company_id", companyId);
            hr.put("companyId", companyId);
            hr.put("fullName", fullName);
            hr.put("email", email);
            hr.put("username", username);

            Map<String, Object> response =
                    success(
                            "HR registered successfully"
                    );

            response.put("hr", hr);

            return response;

        } catch (Exception e) {

            return error(
                    "HR registration failed: "
                            + e.getMessage()
            );
        }
    }

    // =========================================================
    // HR LOGIN
    // =========================================================

    @PostMapping("/auth/hr-login")
    public Map<String, Object> hrLogin(
            @RequestBody Map<String, Object> body) {

        String username =
                value(body, "username");

        String password =
                value(body, "password");

        if (username.isBlank()
                || password.isBlank()) {

            return error(
                    "Username and password are required"
            );
        }

        try {

            List<Map<String, Object>> rows =
                    db.queryForList(
                            """
                            SELECT
                                h.hr_id,
                                h.company_id,
                                h.fullName,
                                h.email,
                                h.username,
                                c.companyName,
                                c.email AS companyEmail,
                                c.phone AS companyPhone,
                                c.website AS companyWebsite,
                                c.type AS companyType,
                                c.location AS companyLocation
                            FROM hr h
                            INNER JOIN companies c
                                ON h.company_id = c.company_id
                            WHERE h.username = ?
                              AND h.passwordHash = ?
                            """,
                            username,
                            hashPassword(password)
                    );

            if (rows.isEmpty()) {

                return error(
                        "Invalid HR username or password"
                );
            }

            Map<String, Object> hr =
                    rows.get(0);

            Map<String, Object> response =
                    new HashMap<>();

            response.put("status", "success");
            response.put(
                    "message",
                    "HR login successful"
            );
            response.put("role", "hr");
            response.put("user", hr);

            return response;

        } catch (Exception e) {

            return error(
                    "HR login failed: "
                            + e.getMessage()
            );
        }
    }

    // =========================================================
    // COMPANY LOGIN
    // =========================================================

    @PostMapping("/auth/company-login")
    public Map<String, Object> companyLogin(
            @RequestBody Map<String, Object> body) {

        String username = value(body, "username");
        String password = value(body, "password");

        if (username.isBlank() || password.isBlank()) {
            return error("Username and password are required");
        }

        try {
            /*
             * The company account is the HR login mapped to a row in
             * companies. Use different aliases for both IDs so JDBC cannot
             * overwrite one duplicate "company_id" result-map key.
             */
            List<Map<String, Object>> rows = db.queryForList(
                    """
                    SELECT
                        h.hr_id,
                        h.company_id AS hr_company_id,
                        h.fullName AS hrName,
                        h.email AS hrEmail,
                        h.username,
                        c.company_id AS company_id,
                        c.companyName,
                        c.email AS companyEmail,
                        c.phone,
                        c.website,
                        c.type,
                        c.industry,
                        c.location
                    FROM hr h
                    LEFT JOIN companies c
                        ON h.company_id = c.company_id
                    WHERE h.username = ?
                      AND h.passwordHash = ?
                    """,
                    username,
                    hashPassword(password)
            );

            if (rows.isEmpty()) {
                return error("Invalid company HR username or password. Check that this username exists in the hr table and that the password is correct.");
            }

            Map<String, Object> companyUser = new HashMap<>(rows.get(0));
            Object rawCompanyId = companyUser.get("company_id");

            // A valid HR login must reference an existing companies row.
            if (rawCompanyId == null) {
                return error("This HR account is not linked to an existing company. Check hr.company_id against companies.company_id.");
            }

            final int companyId;
            try {
                if (rawCompanyId instanceof Number number) {
                    companyId = number.intValue();
                } else {
                    companyId = Integer.parseInt(String.valueOf(rawCompanyId).trim());
                }
            } catch (NumberFormatException ex) {
                return error("The company ID linked to this HR account is invalid.");
            }

            if (companyId <= 0) {
                return error("The company ID linked to this HR account is invalid.");
            }

            // Normalize field names expected by the existing Company Dashboard.
            companyUser.put("company_id", companyId);
            companyUser.put("companyId", companyId);
            companyUser.put("id", companyId);
            companyUser.put("role", "company");
            companyUser.put("email", companyUser.get("companyEmail"));
            companyUser.remove("hr_company_id");

            Map<String, Object> company = new HashMap<>();
            company.put("company_id", companyId);
            company.put("companyId", companyId);
            company.put("id", companyId);
            company.put("companyName", companyUser.get("companyName"));
            company.put("email", companyUser.get("companyEmail"));
            company.put("phone", companyUser.get("phone"));
            company.put("website", companyUser.get("website"));
            company.put("type", companyUser.get("type"));
            company.put("industry", companyUser.get("industry"));
            company.put("location", companyUser.get("location"));

            Map<String, Object> response = new HashMap<>();
            response.put("status", "success");
            response.put("message", "Company HR login successful");
            response.put("role", "company");
            response.put("company_id", companyId);
            response.put("companyId", companyId);
            response.put("id", companyId);
            response.put("company", company);
            response.put("user", companyUser);
            return response;

        } catch (Exception e) {
            // Keep implementation details in the backend terminal only.
            e.printStackTrace();
            return error("Company login failed. Check the backend terminal for details.");
        }
    }

    // =========================================================
    // GET ALL HR ACCOUNTS
    // =========================================================

    @GetMapping("/hr")
    public List<Map<String, Object>> getHrAccounts() {

        return db.queryForList(
                """
                SELECT
                    h.hr_id,
                    h.company_id,
                    c.companyName,
                    h.fullName,
                    h.email,
                    h.username
                FROM hr h
                INNER JOIN companies c
                    ON h.company_id = c.company_id
                ORDER BY h.hr_id DESC
                """
        );
    }

    // =========================================================
    // GET HR ACCOUNTS FOR COMPANY
    // =========================================================

    @GetMapping("/companies/{companyId}/hr")
    public List<Map<String, Object>> getCompanyHr(
            @PathVariable int companyId) {

        return db.queryForList(
                """
                SELECT
                    h.hr_id,
                    h.company_id,
                    c.companyName,
                    h.fullName,
                    h.email,
                    h.username
                FROM hr h
                INNER JOIN companies c
                    ON h.company_id = c.company_id
                WHERE h.company_id = ?
                ORDER BY h.hr_id DESC
                """,
                companyId
        );
    }

    // =========================================================
    // GET COMPANIES
    // =========================================================

    @GetMapping("/companies")
    public List<Map<String, Object>> getCompanies() {

        return db.queryForList(
                """
                SELECT
                    company_id,
                    companyName,
                    email,
                    phone,
                    website,
                    type,
                    industry,
                    location
                FROM companies
                ORDER BY company_id DESC
                """
        );
    }

    // =========================================================
    // GET SINGLE COMPANY
    // =========================================================

    @GetMapping("/companies/{companyId}")
    public Map<String, Object> getCompany(
            @PathVariable int companyId) {

        try {

            List<Map<String, Object>> rows =
                    db.queryForList(
                            """
                            SELECT
                                company_id,
                                companyName,
                                email,
                                phone,
                                website,
                                type,
                                industry,
                                location,
                                username,
                                description
                            FROM companies
                            WHERE company_id = ?
                            """,
                            companyId
                    );

            if (rows.isEmpty()) {

                return error(
                        "Company not found"
                );
            }

            Map<String, Object> company =
                    rows.get(0);

            company.put(
                    "id",
                    company.get("company_id")
            );

            company.put(
                    "companyId",
                    company.get("company_id")
            );

            Map<String, Object> response =
                    success(
                            "Company fetched successfully"
                    );

            response.put(
                    "company",
                    company
            );

            return response;

        } catch (Exception e) {

            return error(
                    "Unable to fetch company: "
                            + e.getMessage()
            );
        }
    }

    // =========================================================
    // UPDATE COMPANY
    // =========================================================

    @PutMapping("/companies/{companyId}")
    public Map<String, Object> updateCompany(
            @PathVariable int companyId,
            @RequestBody Map<String, Object> body) {

        try {

            String companyName =
                    value(body, "companyName");

            String email =
                    value(body, "email");

            String phone =
                    value(body, "phone");

            String website =
                    value(body, "website");

            String type =
                    value(body, "type");

            String industry =
                    value(body, "industry");

            String location =
                    value(body, "location");

            String username =
                    value(body, "username");

            String description =
                    value(body, "description");

            if (companyName.isBlank()
                    || email.isBlank()
                    || phone.isBlank()
                    || website.isBlank()
                    || (type.isBlank() && industry.isBlank())
                    || location.isBlank()) {

                return error(
                        "Company name, email, phone, website, industry and location are required"
                );
            }

            Integer existing =
                    db.queryForObject(
                            """
                            SELECT COUNT(*)
                            FROM companies
                            WHERE company_id = ?
                            """,
                            Integer.class,
                            companyId
                    );

            if (existing == null
                    || existing == 0) {

                return error(
                        "Company not found"
                );
            }

            Integer duplicate =
                    db.queryForObject(
                            """
                            SELECT COUNT(*)
                            FROM companies
                            WHERE (email = ? OR companyName = ?)
                              AND company_id <> ?
                            """,
                            Integer.class,
                            email,
                            companyName,
                            companyId
                    );

            if (duplicate != null
                    && duplicate > 0) {

                return error(
                        "Another company already uses this email or company name"
                );
            }

            db.update(
                    """
                    UPDATE companies
                    SET companyName = ?,
                        email = ?,
                        phone = ?,
                        website = ?,
                        type = ?,
                        industry = CASE WHEN ? <> '' THEN ? ELSE industry END,
                        location = ?,
                        username = ?,
                        description = ?
                    WHERE company_id = ?
                    """,
                    companyName,
                    email,
                    phone,
                    website,
                    type,
                    industry,
                    industry,
                    location,
                    username,
                    description,
                    companyId
            );

            Map<String, Object> company =
                    db.queryForMap(
                            """
                            SELECT
                                company_id,
                                companyName,
                                email,
                                phone,
                                website,
                                type,
                                industry,
                                location,
                                username,
                                description
                            FROM companies
                            WHERE company_id = ?
                            """,
                            companyId
                    );

            company.put(
                    "id",
                    company.get("company_id")
            );

            company.put(
                    "companyId",
                    company.get("company_id")
            );

            Map<String, Object> response =
                    success(
                            "Company profile updated successfully"
                    );

            response.put(
                    "company",
                    company
            );

            return response;

        } catch (Exception e) {

            return error(
                    "Company profile update failed: "
                            + e.getMessage()
            );
        }
    }

    // =========================================================
    // GET ALL PLACEMENT DRIVES
    // =========================================================

    @GetMapping("/placement-drives")
    public List<Map<String, Object>> getPlacementDrives() {

        return db.queryForList(
                """
                SELECT
                    d.drive_id,
                    d.company_id,
                    c.companyName,

                    d.jobTitle,
                    d.eligibility,
                    d.jobType,
                    d.drive_Date,
                    d.package_offered,

                    d.application_deadline,
                    d.minimum_cgpa,
                    d.location,
                    d.skills,
                    d.description,
                    d.approval_status

                FROM placement_drives d

                INNER JOIN companies c
                    ON d.company_id = c.company_id

                WHERE d.approval_status = 'APPROVED'

                ORDER BY d.drive_id DESC
                """
        );
    }

    // =========================================================
    // GET PLACEMENT DRIVES FOR COMPANY
    // =========================================================

    @GetMapping("/placement-drives/company/{companyId}")
    public List<Map<String, Object>> getCompanyPlacementDrives(
            @PathVariable int companyId) {

        return db.queryForList(
                """
                SELECT
                    d.drive_id,
                    d.company_id,
                    c.companyName,

                    d.jobTitle,
                    d.eligibility,
                    d.jobType,
                    d.drive_Date,
                    d.package_offered,

                    d.application_deadline,
                    d.minimum_cgpa,
                    d.location,
                    d.skills,
                    d.description,
                    d.approval_status

                FROM placement_drives d

                INNER JOIN companies c
                    ON d.company_id = c.company_id

                WHERE d.company_id = ?

                ORDER BY d.drive_id DESC
                """,
                companyId
        );
    }

    // =========================================================
    // CREATE PLACEMENT DRIVE
    // =========================================================

    @PostMapping("/placement-drives")
    public Map<String, Object> createPlacementDrive(
            @RequestBody Map<String, Object> body) {

        try {

            String companyIdText =
                    value(body, "company_id");

            String jobTitle =
                    value(body, "jobTitle");

            String eligibility =
                    value(body, "eligibility");

            String jobType =
                    value(body, "jobType");

            String driveDate =
                    value(body, "drive_Date");

            String packageOffered =
                    value(body, "package_offered");

            String applicationDeadline =
                    value(body, "application_deadline");

            String minimumCgpa =
                    value(body, "minimum_cgpa");

            String location =
                    value(body, "location");

            String skills =
                    value(body, "skills");

            String description =
                    value(body, "description");

            if (companyIdText.isBlank()
                    || jobTitle.isBlank()
                    || eligibility.isBlank()
                    || jobType.isBlank()
                    || driveDate.isBlank()
                    || packageOffered.isBlank()) {

                return error(
                        "Company, job title, eligibility, job type, drive date and package are required"
                );
            }

            Integer companyId;

            try {

                companyId =
                        Integer.parseInt(
                                companyIdText
                        );

            } catch (NumberFormatException e) {

                return error(
                        "Invalid company ID"
                );
            }

            Integer companyCount =
                    db.queryForObject(
                            """
                            SELECT COUNT(*)
                            FROM companies
                            WHERE company_id = ?
                            """,
                            Integer.class,
                            companyId
                    );

            if (companyCount == null
                    || companyCount == 0) {

                return error(
                        "Company not found"
                );
            }

            Date driveDateValue;

            try {

                driveDateValue =
                        Date.valueOf(
                                driveDate
                        );

            } catch (IllegalArgumentException e) {

                return error(
                        "Invalid drive date. Use YYYY-MM-DD format"
                );
            }

            Double packageValue;

            try {

                packageValue =
                        Double.parseDouble(
                                packageOffered
                        );

            } catch (NumberFormatException e) {

                return error(
                        "Package must be a valid number"
                );
            }

            Date deadlineValue = null;

            if (!applicationDeadline.isBlank()) {

                try {

                    deadlineValue =
                            Date.valueOf(
                                    applicationDeadline
                            );

                } catch (IllegalArgumentException e) {

                    return error(
                            "Invalid application deadline. Use YYYY-MM-DD format"
                    );
                }
            }

            Double cgpaValue = null;

            if (!minimumCgpa.isBlank()) {

                try {

                    cgpaValue =
                            Double.parseDouble(
                                    minimumCgpa
                            );

                } catch (NumberFormatException e) {

                    return error(
                            "Minimum CGPA must be a valid number"
                    );
                }

                if (cgpaValue < 0
                        || cgpaValue > 10) {

                    return error(
                            "Minimum CGPA must be between 0 and 10"
                    );
                }
            }

            int affected =
                    db.update(
                            """
                            INSERT INTO placement_drives
                            (
                                company_id,
                                jobTitle,
                                eligibility,
                                jobType,
                                drive_Date,
                                package_offered,
                                application_deadline,
                                minimum_cgpa,
                                location,
                                skills,
                                description,
                                approval_status
                            )
                            VALUES
                            (
                                ?, ?, ?, ?, ?, ?,
                                ?, ?, ?, ?, ?, ?
                            )
                            """,
                            companyId,
                            jobTitle,
                            eligibility,
                            jobType,
                            driveDateValue,
                            packageValue,
                            deadlineValue,
                            cgpaValue,
                            location,
                            skills,
                            description,
                            "PENDING"
                    );

            if (affected == 0) {

                return error(
                        "Placement drive could not be created"
                );
            }

            Integer driveId =
                    db.queryForObject(
                            """
                            SELECT drive_id
                            FROM placement_drives
                            WHERE company_id = ?
                              AND jobTitle = ?
                              AND drive_Date = ?
                            ORDER BY drive_id DESC
                            LIMIT 1
                            """,
                            Integer.class,
                            companyId,
                            jobTitle,
                            driveDateValue
                    );

            Map<String, Object> response =
                    success(
                            "Placement drive created successfully"
                    );

            response.put(
                    "drive_id",
                    driveId
            );

            return response;

        } catch (Exception e) {

            return error(
                    "Placement drive creation failed: "
                            + e.getMessage()
            );
        }
    }

    // =========================================================
    // UPDATE PLACEMENT DRIVE
    // =========================================================

    @PutMapping("/placement-drives/{driveId}")
    public Map<String, Object> updatePlacementDrive(
            @PathVariable int driveId,
            @RequestBody Map<String, Object> body) {

        try {

            String jobTitle =
                    value(body, "jobTitle");

            String eligibility =
                    value(body, "eligibility");

            String jobType =
                    value(body, "jobType");

            String driveDate =
                    value(body, "drive_Date");

            String packageOffered =
                    value(body, "package_offered");

            String applicationDeadline =
                    value(body, "application_deadline");

            String minimumCgpa =
                    value(body, "minimum_cgpa");

            String location =
                    value(body, "location");

            String skills =
                    value(body, "skills");

            String description =
                    value(body, "description");

            if (jobTitle.isBlank()
                    || eligibility.isBlank()
                    || jobType.isBlank()
                    || driveDate.isBlank()
                    || packageOffered.isBlank()) {

                return error(
                        "Job title, eligibility, job type, drive date and package are required"
                );
            }

            Integer driveCount =
                    db.queryForObject(
                            """
                            SELECT COUNT(*)
                            FROM placement_drives
                            WHERE drive_id = ?
                            """,
                            Integer.class,
                            driveId
                    );

            if (driveCount == null
                    || driveCount == 0) {

                return error(
                        "Placement drive not found"
                );
            }

            Date driveDateValue;

            try {

                driveDateValue =
                        Date.valueOf(
                                driveDate
                        );

            } catch (IllegalArgumentException e) {

                return error(
                        "Invalid drive date. Use YYYY-MM-DD format"
                );
            }

            Double packageValue;

            try {

                packageValue =
                        Double.parseDouble(
                                packageOffered
                        );

            } catch (NumberFormatException e) {

                return error(
                        "Package must be a valid number"
                );
            }

            Date deadlineValue = null;

            if (!applicationDeadline.isBlank()) {

                try {

                    deadlineValue =
                            Date.valueOf(
                                    applicationDeadline
                            );

                } catch (IllegalArgumentException e) {

                    return error(
                            "Invalid application deadline. Use YYYY-MM-DD format"
                    );
                }
            }

            Double cgpaValue = null;

            if (!minimumCgpa.isBlank()) {

                try {

                    cgpaValue =
                            Double.parseDouble(
                                    minimumCgpa
                            );

                } catch (NumberFormatException e) {

                    return error(
                            "Minimum CGPA must be a valid number"
                    );
                }

                if (cgpaValue < 0
                        || cgpaValue > 10) {

                    return error(
                            "Minimum CGPA must be between 0 and 10"
                    );
                }
            }

            int affected =
                    db.update(
                            """
                            UPDATE placement_drives
                            SET
                                jobTitle = ?,
                                eligibility = ?,
                                jobType = ?,
                                drive_Date = ?,
                                package_offered = ?,
                                application_deadline = ?,
                                minimum_cgpa = ?,
                                location = ?,
                                skills = ?,
                                description = ?,
                                approval_status = 'PENDING'
                            WHERE drive_id = ?
                            """,
                            jobTitle,
                            eligibility,
                            jobType,
                            driveDateValue,
                            packageValue,
                            deadlineValue,
                            cgpaValue,
                            location,
                            skills,
                            description,
                            driveId
                    );

            if (affected == 0) {

                return error(
                        "Placement drive was not updated"
                );
            }

            return success(
                    "Placement drive updated successfully"
            );

        } catch (Exception e) {

            return error(
                    "Placement drive update failed: "
                            + e.getMessage()
            );
        }
    }

    // =========================================================
    // DELETE PLACEMENT DRIVE
    // =========================================================

    @DeleteMapping("/placement-drives/{driveId}")
    public Map<String, Object> deletePlacementDrive(
            @PathVariable int driveId) {

        try {

            Integer driveCount =
                    db.queryForObject(
                            """
                            SELECT COUNT(*)
                            FROM placement_drives
                            WHERE drive_id = ?
                            """,
                            Integer.class,
                            driveId
                    );

            if (driveCount == null
                    || driveCount == 0) {

                return error(
                        "Placement drive not found"
                );
            }

            try {

                db.update(
                        """
                        DELETE FROM job_applications
                        WHERE drive_id = ?
                        """,
                        driveId
                );

            } catch (Exception ignored) {

                // Continue when no dependent applications exist.
            }

            int affected =
                    db.update(
                            """
                            DELETE FROM placement_drives
                            WHERE drive_id = ?
                            """,
                            driveId
                    );

            if (affected == 0) {

                return error(
                        "Placement drive could not be deleted"
                );
            }

            return success(
                    "Placement drive deleted successfully"
            );

        } catch (Exception e) {

            return error(
                    "Placement drive deletion failed: "
                            + e.getMessage()
            );
        }
    }

    // =========================================================
    // GET PENDING PLACEMENT DRIVES FOR ADMIN
    // =========================================================

    @GetMapping("/admin/placement-drives/pending")
    public List<Map<String, Object>> getPendingPlacementDrives() {

        return db.queryForList(
                """
                SELECT
                    d.drive_id,
                    d.company_id,
                    c.companyName,
                    d.jobTitle,
                    d.eligibility,
                    d.jobType,
                    d.drive_Date,
                    d.package_offered,
                    d.application_deadline,
                    d.minimum_cgpa,
                    d.location,
                    d.skills,
                    d.description,
                    d.approval_status
                FROM placement_drives d
                INNER JOIN companies c
                    ON d.company_id = c.company_id
                WHERE d.approval_status = 'PENDING'
                ORDER BY d.drive_id DESC
                """
        );
    }

    // =========================================================
    // APPROVE PLACEMENT DRIVE
    // =========================================================

    @PutMapping("/placement-drives/{driveId}/approve")
    public Map<String, Object> approvePlacementDrive(
            @PathVariable int driveId) {

        try {

            int affected = db.update(
                    """
                    UPDATE placement_drives
                    SET approval_status = 'APPROVED'
                    WHERE drive_id = ?
                    """,
                    driveId
            );

            if (affected == 0) {
                return error("Placement drive not found");
            }

            return success(
                    "Placement drive approved successfully"
            );

        } catch (Exception e) {

            return error(
                    "Approval failed: " + e.getMessage()
            );
        }
    }

    // =========================================================
    // REJECT PLACEMENT DRIVE
    // =========================================================

    @PutMapping("/placement-drives/{driveId}/reject")
    public Map<String, Object> rejectPlacementDrive(
            @PathVariable int driveId) {

        try {

            int affected = db.update(
                    """
                    UPDATE placement_drives
                    SET approval_status = 'REJECTED'
                    WHERE drive_id = ?
                    """,
                    driveId
            );

            if (affected == 0) {
                return error("Placement drive not found");
            }

            return success(
                    "Placement drive rejected successfully"
            );

        } catch (Exception e) {

            return error(
                    "Rejection failed: " + e.getMessage()
            );
        }
    }

    // =========================================================
    // APPLY FOR PLACEMENT DRIVE
    // =========================================================

    @PostMapping("/applications")
    public Map<String, Object> applyForDrive(
            @RequestBody Map<String, Object> body) {

        try {
            Integer studentId = Integer.parseInt(value(body, "student_id"));
            Integer driveId = Integer.parseInt(value(body, "drive_id"));

            Integer approvedCount = db.queryForObject(
                    """
                    SELECT COUNT(*) FROM placement_drives
                    WHERE drive_id = ? AND approval_status = 'APPROVED'
                    """,
                    Integer.class, driveId);

            if (approvedCount == null || approvedCount == 0) {
                return error("This placement drive is not approved by admin");
            }

            Map<String, Object> student = db.queryForMap(
                    """
                    SELECT course, department, tenthPercentage,
                           twelfthPercentage, cgpa, placedCompany
                    FROM students WHERE id = ?
                    """,
                    studentId);

            Map<String, Object> drive = db.queryForMap(
                    """
                    SELECT eligibility, minimum_cgpa
                    FROM placement_drives WHERE drive_id = ?
                    """,
                    driveId);

            String eligibility = String.valueOf(drive.get("eligibility") == null
                    ? "" : drive.get("eligibility")).trim();
            String course = String.valueOf(student.get("course") == null
                    ? "" : student.get("course")).trim().toLowerCase(Locale.ROOT)
                    .replace(" ", "").replace(".", "");
            String department = String.valueOf(student.get("department") == null
                    ? "" : student.get("department")).trim().toLowerCase(Locale.ROOT);

            if (student.get("placedCompany") != null
                    && !String.valueOf(student.get("placedCompany")).isBlank()) {
                return error("You are already placed and cannot apply for another drive.");
            }

            // Approach 1: degree/course list, for example:
            // BCA, MCA, B.Sc - Minimum 60%
            String normalizedEligibility = eligibility.toLowerCase(Locale.ROOT)
                    .replace(" ", "").replace(".", "");
            boolean hasDegreeList = normalizedEligibility.contains("bca")
                    || normalizedEligibility.contains("mca")
                    || normalizedEligibility.contains("bsc");

            if (hasDegreeList) {
                boolean courseAllowed =
                        (normalizedEligibility.contains("bca") && course.contains("bca"))
                        || (normalizedEligibility.contains("mca") && course.contains("mca"))
                        || (normalizedEligibility.contains("bsc")
                            && (course.contains("bsc") || course.contains("bachelorofscience")));

                if (!courseAllowed) {
                    return error("You are not eligible for this drive. Eligible courses: "
                            + eligibilityCourseList(eligibility));
                }

                java.util.regex.Matcher percentageMatcher =
                        java.util.regex.Pattern.compile("(?i)minimum\\s*(\\d+(?:\\.\\d+)?)\\s*%")
                                .matcher(eligibility);
                if (percentageMatcher.find()) {
                    double requiredPercentage = Double.parseDouble(percentageMatcher.group(1));
                    double tenth = toNumber(student.get("tenthPercentage"));
                    double twelfth = toNumber(student.get("twelfthPercentage"));
                    if (tenth < requiredPercentage || twelfth < requiredPercentage) {
                        return error("You are not eligible for this drive. Minimum "
                                + requiredPercentage + "% is required in both 10th and 12th. Your 10th: "
                                + tenth + "%, 12th: " + twelfth + "%.");
                    }
                }
            }

            // Approach 2: department restriction, for example:
            // Only Computer Science students with 7.0 CGPA
            if (eligibility.toLowerCase(Locale.ROOT).contains("computer science")) {
                if (!department.contains("computer science")
                        && !department.equals("cs")
                        && !department.contains("cse")) {
                    return error("You are not eligible for this drive. Only Computer Science students can apply.");
                }
            }

            java.util.regex.Matcher eligibilityCgpaMatcher =
                    java.util.regex.Pattern.compile("(?i)(\\d+(?:\\.\\d+)?)\\s*cgpa")
                            .matcher(eligibility);
            double requiredCgpa = 0;
            if (eligibilityCgpaMatcher.find()) {
                requiredCgpa = Double.parseDouble(eligibilityCgpaMatcher.group(1));
            }
            if (drive.get("minimum_cgpa") != null) {
                requiredCgpa = Math.max(requiredCgpa, toNumber(drive.get("minimum_cgpa")));
            }
            if (requiredCgpa > 0) {
                double studentCgpa = toNumber(student.get("cgpa"));
                if (studentCgpa < requiredCgpa) {
                    return error("You are not eligible for this drive. Minimum CGPA required: "
                            + requiredCgpa + ". Your CGPA: " + studentCgpa + ".");
                }
            }

            Integer count = db.queryForObject(
                    """
                    SELECT COUNT(*) FROM job_applications
                    WHERE student_id = ? AND drive_id = ?
                    """,
                    Integer.class, studentId, driveId);

            if (count != null && count > 0) {
                return error("Student has already applied for this drive");
            }

            db.update(
                    "INSERT INTO job_applications (student_id, drive_id, applied_at) VALUES (?, ?, CURRENT_TIMESTAMP)",
                    studentId, driveId);

            return success("Application submitted successfully");

        } catch (org.springframework.dao.EmptyResultDataAccessException e) {
            return error("Student or placement drive not found.");
        } catch (Exception e) {
            return error("Application failed: " + e.getMessage());
        }
    }

    private double toNumber(Object value) {
        if (value == null || String.valueOf(value).isBlank()) return 0;
        try {
            return Double.parseDouble(String.valueOf(value).replace("%", "").trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private String eligibilityCourseList(String eligibility) {
        java.util.List<String> courses = new java.util.ArrayList<>();
        String normalized = eligibility.toLowerCase(Locale.ROOT).replace(" ", "").replace(".", "");
        if (normalized.contains("bca")) courses.add("BCA");
        if (normalized.contains("mca")) courses.add("MCA");
        if (normalized.contains("bsc")) courses.add("B.Sc");
        return String.join(", ", courses);
    }

    // =========================================================
    // GET APPLICATIONS
    // =========================================================

    @GetMapping("/applications")
    public List<Map<String, Object>> getApplications() {

        return db.queryForList(
                """
                SELECT
                    a.application_id,
                    a.student_id,
                    s.student_id AS studentId,
                    s.fullName AS studentName,
                    s.email AS studentEmail,
                    s.department AS department,
                    a.drive_id,
                    c.companyName,
                    d.jobTitle,
                    d.jobType,
                    COALESCE(a.application_status, 'APPLIED') AS applicationStatus,
                    a.applied_at AS applicationDate
                FROM job_applications a
                INNER JOIN students s
                    ON a.student_id = s.id
                INNER JOIN placement_drives d
                    ON a.drive_id = d.drive_id
                INNER JOIN companies c
                    ON d.company_id = c.company_id
                ORDER BY a.application_id DESC
                """
        );
    }

    // =========================================================
    // GET APPLICATIONS FOR A COMPANY
    // =========================================================

    @GetMapping("/applications/company/{companyId}")
    public List<Map<String, Object>> getCompanyApplications(
            @PathVariable int companyId) {

        return db.queryForList(
        """
        SELECT
            a.application_id,
            a.student_id,
            s.student_id AS studentCode,
            s.student_id AS studentId,
            s.fullName AS fullName,
            s.fullName AS studentName,
            s.email AS email,
            s.email AS studentEmail,
            s.mobile AS mobile,
            s.department AS department,
            s.course AS course,
            s.gender AS gender,
            s.dob AS dob,
            a.drive_id,
            d.jobTitle,
            d.jobType,
            c.companyName,
            a.applied_at AS applicationDate,
            COALESCE(a.application_status, 'APPLIED') AS application_status,
            COALESCE(a.application_status, 'APPLIED') AS applicationStatus,
            COALESCE(a.application_status, 'APPLIED') AS status
        FROM job_applications a
        INNER JOIN students s
            ON a.student_id = s.id
        INNER JOIN placement_drives d
            ON a.drive_id = d.drive_id
        INNER JOIN companies c
            ON d.company_id = c.company_id
        WHERE d.company_id = ?
        ORDER BY a.application_id DESC
        """,
        companyId
);
    }

    // =========================================================
    // UPDATE APPLICATION STATUS
    // =========================================================

    @PutMapping("/applications/{applicationId}/status")
    @Transactional
    public Map<String, Object> updateApplicationStatus(
            @PathVariable int applicationId,
            @RequestBody Map<String, Object> body) {

        try {
            String status = value(body, "status").toUpperCase();
            if (!List.of("APPLIED", "SHORTLISTED", "SELECTED", "REJECTED").contains(status)) {
                return error("Invalid status. Use APPLIED, SHORTLISTED, SELECTED or REJECTED.");
            }

            List<Map<String, Object>> rows = db.queryForList(
                    """
                    SELECT a.application_id, a.student_id, a.drive_id, d.company_id,
                           COALESCE(a.application_status, 'APPLIED') AS previous_status,
                           c.companyName, d.package_offered, d.jobTitle
                    FROM job_applications a
                    INNER JOIN placement_drives d ON a.drive_id = d.drive_id
                    INNER JOIN companies c ON c.company_id = d.company_id
                    WHERE a.application_id = ?
                    """,
                    applicationId
            );
            if (rows.isEmpty()) return error("Application not found");

            Map<String, Object> row = rows.get(0);
            int studentId = ((Number) row.get("student_id")).intValue();
            int driveId = ((Number) row.get("drive_id")).intValue();
            int companyId = ((Number) row.get("company_id")).intValue();
            String previousStatus = String.valueOf(row.get("previous_status"));

            if ("SELECTED".equals(status)) {
                Integer lockedStudent = db.queryForObject(
                        "SELECT id FROM students WHERE id = ? FOR UPDATE",
                        Integer.class, studentId
                );
                if (lockedStudent == null) return error("Student not found.");

                Integer alreadyPlaced = db.queryForObject(
                        "SELECT COUNT(*) FROM students WHERE id = ? AND placedCompany IS NOT NULL AND TRIM(placedCompany) <> ''",
                        Integer.class, studentId
                );
                if (alreadyPlaced != null && alreadyPlaced > 0) {
                    return error("This student is already placed and cannot be selected for another placement drive.");
                }

                Integer incompleteOrFailedRounds = db.queryForObject(
                        """
                        SELECT COUNT(*) FROM placement_rounds pr
                        WHERE pr.drive_id = ?
                          AND (pr.passing_marks IS NULL OR NOT EXISTS (
                              SELECT 1 FROM results r
                              WHERE r.student_id = ? AND r.drive_id = ?
                                AND r.round_id = pr.round_id
                              GROUP BY r.student_id, r.drive_id, r.round_id
                              HAVING MIN(r.marks) >= pr.passing_marks
                          ))
                        """,
                        Integer.class, driveId, studentId, driveId
                );
                Integer totalRounds = db.queryForObject(
                        "SELECT COUNT(*) FROM placement_rounds WHERE drive_id = ?",
                        Integer.class, driveId
                );
                if (totalRounds == null || totalRounds == 0
                        || incompleteOrFailedRounds == null || incompleteOrFailedRounds > 0) {
                    return error("Student cannot be selected yet. Create at least one placement round, enter the student result for every round, and ensure the student has PASS marks in all rounds.");
                }
            }

            db.update(
                    "UPDATE job_applications SET application_status = ? WHERE application_id = ?",
                    status, applicationId
            );

            if ("SELECTED".equals(status)) {
                Integer selectionCount = db.queryForObject(
                        "SELECT COUNT(*) FROM selections WHERE application_id = ?",
                        Integer.class, applicationId
                );
                if (selectionCount == null || selectionCount == 0) {
                    db.update(
                            "INSERT INTO selections (application_id, student_id, company_id, drive_id) VALUES (?, ?, ?, ?)",
                            applicationId, studentId, companyId, driveId
                    );
                }

                // Company selection immediately confirms the student's one final placement.
                int placed = db.update(
                        """
                        UPDATE students
                        SET placedCompany = ?, packageOffered = ?
                        WHERE id = ? AND (placedCompany IS NULL OR TRIM(placedCompany) = '')
                        """,
                        row.get("companyName"), row.get("package_offered"), studentId
                );
                if (placed == 0) {
                    throw new IllegalStateException("Student placement could not be confirmed.");
                }

                // Create the offer letter record automatically; the student can download its PDF.
                Integer existingOffer = db.queryForObject(
                        "SELECT COUNT(*) FROM offer_letters WHERE student_id = ? AND drive_id = ?",
                        Integer.class, studentId, driveId
                );
                if (existingOffer == null || existingOffer == 0) {
                    db.update(
                            "INSERT INTO offer_letters (student_id, drive_id, Offer_date, admin_status, admin_confirmed_at) VALUES (?, ?, CURRENT_DATE, 'CONFIRMED', CURRENT_TIMESTAMP)",
                            studentId, driveId
                    );
                } else {
                    db.update(
                            "UPDATE offer_letters SET admin_status = 'CONFIRMED', admin_confirmed_at = CURRENT_TIMESTAMP WHERE student_id = ? AND drive_id = ?",
                            studentId, driveId
                    );
                }

                // Close every other application and pending offer for this student.
                db.update(
                        "UPDATE job_applications SET application_status = 'REJECTED' WHERE student_id = ? AND drive_id <> ? AND UPPER(COALESCE(application_status, 'APPLIED')) <> 'REJECTED'",
                        studentId, driveId
                );
                db.update(
                        "DELETE FROM selections WHERE student_id = ? AND drive_id <> ?",
                        studentId, driveId
                );
                db.update(
                        "UPDATE offer_letters SET offer_status = 'REJECTED' WHERE student_id = ? AND drive_id <> ? AND offer_status = 'PENDING'",
                        studentId, driveId
                );
            } else if ("REJECTED".equals(status)) {
                db.update("DELETE FROM selections WHERE application_id = ?", applicationId);
            }

            if (!status.equalsIgnoreCase(previousStatus)) {
                String notificationTitle;
                String notificationMessage;
                switch (status) {
                    case "SHORTLISTED" -> {
                        notificationTitle = "You have been shortlisted";
                        notificationMessage = "Your application has been shortlisted by the company. Please check your student dashboard for updates.";
                    }
                    case "SELECTED" -> {
                        notificationTitle = "Congratulations! You are placed";
                        notificationMessage = "" + row.get("companyName") + " selected you. Your placement is confirmed and your offer letter is now available in your Student Dashboard.";
                    }
                    case "REJECTED" -> {
                        notificationTitle = "Application status updated";
                        notificationMessage = "The company has updated your application status. You were not selected for this placement drive.";
                    }
                    default -> {
                        notificationTitle = "Application status updated";
                        notificationMessage = "Your application status is now " + status + ".";
                    }
                }
                createStudentNotification(studentId, notificationTitle, notificationMessage);
            }

            Map<String, Object> response = success("SELECTED".equals(status)
                    ? "Student selected successfully. Placement confirmed and offer letter generated automatically."
                    : "Application status updated to " + status);
            response.put("application_id", applicationId);
            response.put("application_status", status);
            if ("SELECTED".equals(status)) {
                response.put("placementStatus", "Placed");
                response.put("companyName", row.get("companyName"));
                response.put("packageOffered", row.get("package_offered"));
            }
            return response;
        } catch (Exception e) {
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            return error("Application status update failed: " + e.getMessage());
        }
    }

    // =========================================================
    // GET STUDENT APPLICATIONS
    // =========================================================

    @GetMapping("/students/{id}/applications")
    public List<Map<String, Object>> getStudentApplications(
            @PathVariable int id) {

        return db.queryForList(
                """
                SELECT
                    a.application_id,
                    a.student_id,
                    s.student_id AS studentId,
                    a.drive_id,
                    d.jobTitle,
                    d.eligibility,
                    d.jobType,
                    d.drive_Date,
                    d.package_offered,
                    d.application_deadline,
                    d.minimum_cgpa,
                    d.location,
                    d.skills,
                    d.description,
                    c.companyName
                FROM job_applications a
                INNER JOIN students s
                    ON a.student_id = s.id
                INNER JOIN placement_drives d
                    ON a.drive_id = d.drive_id
                INNER JOIN companies c
                    ON d.company_id = c.company_id
                WHERE a.student_id = ?
                ORDER BY a.application_id DESC
                """,
                id
        );
    }

    // =========================================================
    // CREATE PLACEMENT ROUND - COMPANY ONLY
    // =========================================================

    @PostMapping("/placement-rounds")
    public Map<String, Object> createPlacementRound(
            @RequestBody Map<String, Object> body) {
        try {
            String roundName = value(body, "round_name");
            if (roundName.isBlank()) roundName = value(body, "roundName");
            String driveText = value(body, "drive_id");
            if (driveText.isBlank()) driveText = value(body, "driveId");
            String companyText = value(body, "company_id");
            if (companyText.isBlank()) companyText = value(body, "companyId");

            if (roundName.isBlank() || driveText.isBlank() || companyText.isBlank()) {
                return error("Round name, drive ID and company ID are required");
            }

            int driveId = Integer.parseInt(driveText);
            int companyId = Integer.parseInt(companyText);

            Integer ownership = db.queryForObject(
                    "SELECT COUNT(*) FROM placement_drives WHERE drive_id = ? AND company_id = ?",
                    Integer.class, driveId, companyId);
            if (ownership == null || ownership == 0) {
                return error("This company does not own the selected placement drive");
            }

            // Rounds belong to a drive; application_id remains NULL for drive-wide rounds.
            db.update(
                    "INSERT INTO placement_rounds (round_name, application_id, drive_id) VALUES (?, NULL, ?)",
                    roundName, driveId);

            Map<String, Object> response = success("Placement round created successfully");
            response.put("drive_id", driveId);
            return response;
        } catch (Exception e) {
            return error("Placement round creation failed: " + e.getMessage());
        }
    }

    // =========================================================
    // GET ALL PLACEMENT ROUNDS
    // =========================================================

    @GetMapping("/placement-rounds")
    public List<Map<String, Object>> getPlacementRounds() {

        return db.queryForList(
                """
                SELECT
                    r.round_id,
                    r.round_name,
                    r.application_id,
                    r.drive_id,
                    r.passing_marks
                FROM placement_rounds r
                ORDER BY r.round_id DESC
                """
        );
    }

    // =========================================================
    // GET ROUNDS FOR A COMPANY DRIVE
    // =========================================================

    @GetMapping("/placement-rounds/drive/{driveId}")
    public List<Map<String, Object>> getPlacementRoundsByDrive(
            @PathVariable int driveId) {

        return db.queryForList(
                """
                SELECT
                    r.round_id,
                    r.round_name,
                    r.application_id,
                    r.drive_id,
                    r.passing_marks
                FROM placement_rounds r
                INNER JOIN placement_drives d
                    ON r.drive_id = d.drive_id
                WHERE r.drive_id = ?
                ORDER BY r.round_id DESC
                """,
                driveId
        );
    }

    // =========================================================
    // DELETE PLACEMENT ROUND - COMPANY ONLY
    // =========================================================

    @DeleteMapping("/placement-rounds/{roundId}")
    public Map<String, Object> deletePlacementRound(
            @PathVariable int roundId,
            @RequestParam(required = false) Integer companyId) {

        try {

            if (companyId == null) {
                return error("Company ID is required");
            }

            int affected = db.update(
                    """
                    DELETE r
                    FROM placement_rounds r
                    INNER JOIN placement_drives d
                        ON r.drive_id = d.drive_id
                    WHERE r.round_id = ?
                      AND d.company_id = ?
                    """,
                    roundId,
                    companyId
            );

            if (affected == 0) {
                return error("Placement round not found or company is not authorized");
            }

            return success("Placement round deleted successfully");

        } catch (Exception e) {
            return error("Placement round deletion failed: " + e.getMessage());
        }
    }


    // =========================================================
    // SAVE COMPANY-DEFINED PASSING MARKS FOR A ROUND
    // =========================================================

    @PutMapping("/placement-rounds/{roundId}/passing-marks")
    public Map<String, Object> updateRoundPassingMarks(
            @PathVariable int roundId,
            @RequestBody Map<String, Object> body) {
        try {
            String companyText = value(body, "company_id");
            String passingText = value(body, "passing_marks");

            if (passingText.isBlank()) {
                passingText = value(body, "passingMarks");
            }

            if (companyText.isBlank() || passingText.isBlank()) {
                return error("Company ID and passing marks are required");
            }

            int companyId = Integer.parseInt(companyText);
            int passingMarks = Integer.parseInt(passingText);

            if (passingMarks < 0 || passingMarks > 100) {
                return error("Passing marks must be between 0 and 100");
            }

            int affected = db.update(
                    """
                    UPDATE placement_rounds r
                    INNER JOIN placement_drives d
                        ON r.drive_id = d.drive_id
                    SET r.passing_marks = ?
                    WHERE r.round_id = ?
                      AND d.company_id = ?
                    """,
                    passingMarks, roundId, companyId
            );

            if (affected == 0) {
                Integer ownership = db.queryForObject(
                        """
                        SELECT COUNT(*)
                        FROM placement_rounds r
                        INNER JOIN placement_drives d ON r.drive_id = d.drive_id
                        WHERE r.round_id = ? AND d.company_id = ?
                        """,
                        Integer.class, roundId, companyId
                );

                if (ownership == null || ownership == 0) {
                    return error("Placement round not found or company is not authorized");
                }
            }

            Map<String, Object> response =
                    success("Passing marks saved successfully");
            response.put("round_id", roundId);
            response.put("passing_marks", passingMarks);
            return response;

        } catch (NumberFormatException e) {
            return error("Invalid company ID or passing marks");
        } catch (Exception e) {
            return error("Unable to save passing marks: " + e.getMessage());
        }
    }

    // =========================================================
    // CREATE RESULT
    // =========================================================

    @Transactional
    @PostMapping("/results")
    public Map<String, Object> createResult(
            @RequestBody Map<String, Object> body) {
        try {
            String studentText = value(body, "student_id");
            String driveText = value(body, "drive_id");
            String roundText = value(body, "round_id");
            String marksText = value(body, "marks");
            String applicationText = value(body, "application_id");

            if (studentText.isBlank() || driveText.isBlank() ||
                    roundText.isBlank() || marksText.isBlank()) {
                return error("Student, drive, round and marks are required");
            }

            int studentId = Integer.parseInt(studentText);
            int driveId = Integer.parseInt(driveText);
            int roundId = Integer.parseInt(roundText);
            int marks = Integer.parseInt(marksText);
            if (marks < 0 || marks > 100) {
                return error("Marks must be between 0 and 100");
            }

            Integer roundValid = db.queryForObject(
                    "SELECT COUNT(*) FROM placement_rounds WHERE round_id = ? AND drive_id = ?",
                    Integer.class, roundId, driveId);
            if (roundValid == null || roundValid == 0) {
                return error("The selected round does not belong to the selected drive");
            }

            // A student may enter this round only after passing EVERY earlier
            // round in this drive. If legacy duplicate rows exist, all rows for
            // an earlier round must pass; a conflicting FAIL blocks progression.
            Integer incompleteOrFailedEarlierRounds = db.queryForObject(
                    """
                    SELECT COUNT(*)
                    FROM placement_rounds earlier
                    WHERE earlier.drive_id = ?
                      AND earlier.round_id < ?
                      AND (
                          earlier.passing_marks IS NULL
                          OR NOT EXISTS (
                              SELECT 1
                              FROM results priorResult
                              WHERE priorResult.student_id = ?
                                AND priorResult.drive_id = ?
                                AND priorResult.round_id = earlier.round_id
                              GROUP BY priorResult.student_id,
                                       priorResult.drive_id,
                                       priorResult.round_id
                              HAVING MIN(priorResult.marks) >= earlier.passing_marks
                          )
                      )
                    """,
                    Integer.class, driveId, roundId, studentId, driveId);

            if (incompleteOrFailedEarlierRounds != null
                    && incompleteOrFailedEarlierRounds > 0) {
                return error("Student cannot proceed: they must PASS every previous placement round first.");
            }

            Integer applicationValid;
            if (!applicationText.isBlank()) {
                int applicationId = Integer.parseInt(applicationText);
                applicationValid = db.queryForObject(
                        """
                        SELECT COUNT(*) FROM job_applications
                        WHERE application_id = ? AND student_id = ? AND drive_id = ?
                        """,
                        Integer.class, applicationId, studentId, driveId);
            } else {
                applicationValid = db.queryForObject(
                        """
                        SELECT COUNT(*) FROM job_applications
                        WHERE student_id = ? AND drive_id = ?
                        """,
                        Integer.class, studentId, driveId);
            }
            if (applicationValid == null || applicationValid == 0) {
                return error("The student application does not belong to the selected drive");
            }

            // Replace the existing result for this student + drive + round.
            // This removes duplicate legacy rows for this exact combination and
            // ensures the latest submitted marks become the single current result.
            db.update(
                    "DELETE FROM results WHERE student_id = ? AND drive_id = ? AND round_id = ?",
                    studentId, driveId, roundId);

            db.update(
                    "INSERT INTO results (student_id, drive_id, round_id, marks) VALUES (?, ?, ?, ?)",
                    studentId, driveId, roundId, marks);

            return success("Result saved/updated successfully. Existing duplicate rows for this student, drive and round were replaced.");
        } catch (Exception e) {
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            return error("Result save failed: " + e.getMessage());
        }
    }

    // =========================================================
    // GET RESULTS
    // =========================================================

    @GetMapping("/results")
    public List<Map<String, Object>> getResults() {

        // Result and eligibility are computed from the CURRENT passing_marks.
        // Eligibility requires the current row to PASS and every earlier round
        // to have a passing result. Conflicting duplicate marks are treated as
        // NOT ELIGIBLE until that student's result is resaved and deduplicated.
        return db.queryForList(
                """
                SELECT
                    r.student_id,
                    s.student_id AS studentId,
                    s.fullName AS studentName,
                    r.drive_id,
                    d.jobTitle,
                    r.round_id,
                    pr.round_name,
                    r.marks,
                    pr.passing_marks,
                    CASE
                        WHEN pr.passing_marks IS NULL THEN 'PENDING'
                        WHEN r.marks >= pr.passing_marks THEN 'PASS'
                        ELSE 'FAIL'
                    END AS result,
                    CASE
                        WHEN pr.passing_marks IS NULL
                             OR r.marks < pr.passing_marks
                             OR EXISTS (
                                SELECT 1
                                FROM results sameRoundResult
                                WHERE sameRoundResult.student_id = r.student_id
                                  AND sameRoundResult.drive_id = r.drive_id
                                  AND sameRoundResult.round_id = r.round_id
                                  AND sameRoundResult.marks < pr.passing_marks
                             )
                             OR EXISTS (
                                SELECT 1
                                FROM placement_rounds earlier
                                WHERE earlier.drive_id = r.drive_id
                                  AND earlier.round_id < r.round_id
                                  AND (
                                      earlier.passing_marks IS NULL
                                      OR NOT EXISTS (
                                          SELECT 1
                                          FROM results previousResult
                                          WHERE previousResult.student_id = r.student_id
                                            AND previousResult.drive_id = r.drive_id
                                            AND previousResult.round_id = earlier.round_id
                                          GROUP BY previousResult.student_id,
                                                   previousResult.drive_id,
                                                   previousResult.round_id
                                          HAVING MIN(previousResult.marks) >= earlier.passing_marks
                                      )
                                  )
                             ) THEN 'NOT ELIGIBLE'
                        ELSE 'ELIGIBLE'
                    END AS round_eligibility
                FROM results r
                INNER JOIN students s
                    ON r.student_id = s.id
                INNER JOIN placement_drives d
                    ON r.drive_id = d.drive_id
                INNER JOIN placement_rounds pr
                    ON r.round_id = pr.round_id
                ORDER BY s.fullName, d.jobTitle, r.round_id, r.marks
                """
        );
    }

    // =========================================================
    // CREATE SELECTION
    // =========================================================

    @PostMapping("/selections")
    public Map<String, Object> createSelection(
            @RequestBody Map<String, Object> body) {

        try {

            Integer applicationId =
                    Integer.parseInt(
                            value(body, "application_id")
                    );

            Integer studentId =
                    Integer.parseInt(
                            value(body, "student_id")
                    );

            Integer companyId =
                    Integer.parseInt(
                            value(body, "company_id")
                    );

            Integer driveId =
                    Integer.parseInt(
                            value(body, "drive_id")
                    );

            Integer validSelectedApplication = db.queryForObject(
                    """
                    SELECT COUNT(*)
                    FROM job_applications a
                    INNER JOIN placement_drives d ON d.drive_id = a.drive_id
                    WHERE a.application_id = ?
                      AND a.student_id = ?
                      AND a.drive_id = ?
                      AND d.company_id = ?
                      AND UPPER(COALESCE(a.application_status, 'APPLIED')) = 'SELECTED'
                    """,
                    Integer.class, applicationId, studentId, driveId, companyId);
            if (validSelectedApplication == null || validSelectedApplication == 0) {
                return error("Selection blocked: the application must belong to this company and have SELECTED status.");
            }

            Integer totalRounds = db.queryForObject(
                    "SELECT COUNT(*) FROM placement_rounds WHERE drive_id = ?",
                    Integer.class, driveId);
            Integer incompleteOrFailedRounds = db.queryForObject(
                    """
                    SELECT COUNT(*) FROM placement_rounds pr
                    WHERE pr.drive_id = ?
                      AND (pr.passing_marks IS NULL OR NOT EXISTS (
                          SELECT 1 FROM results r
                          WHERE r.student_id = ? AND r.drive_id = ?
                            AND r.round_id = pr.round_id
                          GROUP BY r.student_id, r.drive_id, r.round_id
                          HAVING MIN(r.marks) >= pr.passing_marks
                      ))
                    """,
                    Integer.class, driveId, studentId, driveId);
            if (totalRounds == null || totalRounds == 0
                    || incompleteOrFailedRounds == null || incompleteOrFailedRounds > 0) {
                return error("Student cannot be selected: they must PASS every placement round first.");
            }

            db.update(
                    """
                    INSERT INTO selections
                    (
                        application_id,
                        student_id,
                        company_id,
                        drive_id
                    )
                    VALUES (?, ?, ?, ?)
                    """,
                    applicationId,
                    studentId,
                    companyId,
                    driveId
            );

            return success(
                    "Student selected successfully"
            );

        } catch (Exception e) {

            return error(
                    "Selection failed: "
                            + e.getMessage()
            );
        }
    }

    // =========================================================
    // GET SELECTIONS
    // =========================================================

    @GetMapping("/selections")
    public List<Map<String, Object>> getSelections() {

        return db.queryForList(
                """
                SELECT
                    s.application_id,
                    s.student_id,
                    st.student_id AS studentId,
                    st.fullName AS studentName,
                    s.company_id,
                    c.companyName,
                    s.drive_id,
                    d.jobTitle
                FROM selections s
                INNER JOIN job_applications ja
                    ON ja.application_id = s.application_id
                   AND ja.student_id = s.student_id
                   AND ja.drive_id = s.drive_id
                INNER JOIN students st
                    ON s.student_id = st.id
                INNER JOIN companies c
                    ON s.company_id = c.company_id
                INNER JOIN placement_drives d
                    ON s.drive_id = d.drive_id
                WHERE UPPER(COALESCE(ja.application_status, 'APPLIED')) = 'SELECTED'
                  AND EXISTS (
                    SELECT 1 FROM placement_rounds any_round
                    WHERE any_round.drive_id = s.drive_id
                )
                  AND NOT EXISTS (
                    SELECT 1 FROM placement_rounds pr
                    WHERE pr.drive_id = s.drive_id
                      AND (pr.passing_marks IS NULL OR NOT EXISTS (
                          SELECT 1 FROM results r
                          WHERE r.student_id = s.student_id
                            AND r.drive_id = s.drive_id
                            AND r.round_id = pr.round_id
                          GROUP BY r.student_id, r.drive_id, r.round_id
                          HAVING MIN(r.marks) >= pr.passing_marks
                      ))
                  )
                ORDER BY s.application_id DESC
                """
        );
    }

    // =========================================================
    // CREATE OFFER LETTER
    // =========================================================

    @PostMapping("/offer-letters")
    @Transactional
    public Map<String, Object> createOfferLetter(
            @RequestBody Map<String, Object> body) {
        try {
            String studentText = value(body, "student_id");
            String driveText = value(body, "drive_id");
            String offerDateText = value(body, "Offer_date");
            if (offerDateText.isBlank()) offerDateText = value(body, "offer_date");
            if (studentText.isBlank() || driveText.isBlank() || offerDateText.isBlank()) {
                return error("Student ID, drive ID and offer date are required");
            }

            int studentId = Integer.parseInt(studentText);
            int driveId = Integer.parseInt(driveText);
            Date offerDate = Date.valueOf(offerDateText);

            Integer lockedStudent = db.queryForObject(
                    "SELECT id FROM students WHERE id = ? FOR UPDATE",
                    Integer.class, studentId
            );
            if (lockedStudent == null) return error("Student not found.");

            Integer alreadyPlaced = db.queryForObject(
                    """
                    SELECT COUNT(*) FROM students
                    WHERE id = ? AND placedCompany IS NOT NULL
                      AND TRIM(placedCompany) <> ''
                    """,
                    Integer.class, studentId
            );
            if (alreadyPlaced != null && alreadyPlaced > 0) {
                return error("This student is already placed. Another offer letter cannot be generated.");
            }

            Integer selected = db.queryForObject(
                    """
                    SELECT COUNT(*)
                    FROM selections sel
                    INNER JOIN job_applications ja
                        ON ja.application_id = sel.application_id
                       AND ja.student_id = sel.student_id
                       AND ja.drive_id = sel.drive_id
                    WHERE sel.student_id = ? AND sel.drive_id = ?
                      AND UPPER(COALESCE(ja.application_status, 'APPLIED')) = 'SELECTED'
                    """,
                    Integer.class, studentId, driveId);
            if (selected == null || selected == 0) {
                return error("Offer letters can only be generated for selected students");
            }

            Integer totalRounds = db.queryForObject(
                    "SELECT COUNT(*) FROM placement_rounds WHERE drive_id = ?",
                    Integer.class, driveId);
            Integer incompleteOrFailedRounds = db.queryForObject(
                    """
                    SELECT COUNT(*) FROM placement_rounds pr
                    WHERE pr.drive_id = ?
                      AND (pr.passing_marks IS NULL OR NOT EXISTS (
                          SELECT 1 FROM results r
                          WHERE r.student_id = ? AND r.drive_id = ?
                            AND r.round_id = pr.round_id
                          GROUP BY r.student_id, r.drive_id, r.round_id
                          HAVING MIN(r.marks) >= pr.passing_marks
                      ))
                    """,
                    Integer.class, driveId, studentId, driveId);
            if (totalRounds == null || totalRounds == 0
                    || incompleteOrFailedRounds == null || incompleteOrFailedRounds > 0) {
                return error("Offer letter blocked: student has not passed every placement round.");
            }

            String companyText = value(body, "company_id");
            if (!companyText.isBlank()) {
                int companyId = Integer.parseInt(companyText);
                Integer ownsDrive = db.queryForObject(
                        "SELECT COUNT(*) FROM placement_drives WHERE drive_id = ? AND company_id = ?",
                        Integer.class, driveId, companyId);
                if (ownsDrive == null || ownsDrive == 0) {
                    return error("The company does not own this placement drive");
                }
            }

            Integer existing = db.queryForObject(
                    "SELECT COUNT(*) FROM offer_letters WHERE student_id = ? AND drive_id = ?",
                    Integer.class, studentId, driveId);
            if (existing != null && existing > 0) {
                return error("An offer letter already exists for this student and drive");
            }

            db.update(
                    "INSERT INTO offer_letters (student_id, drive_id, Offer_date) VALUES (?, ?, ?)",
                    studentId, driveId, offerDate);

            String companyName = db.queryForObject(
                    """
                    SELECT c.companyName
                    FROM placement_drives d
                    INNER JOIN companies c ON d.company_id = c.company_id
                    WHERE d.drive_id = ?
                    """,
                    String.class, driveId
            );
            String jobTitle = db.queryForObject(
                    "SELECT jobTitle FROM placement_drives WHERE drive_id = ?",
                    String.class, driveId
            );
            createStudentNotification(
                    studentId,
                    "Your company offer letter is available",
                    (companyName == null ? "The company" : companyName)
                            + " has issued your offer letter for "
                            + (jobTitle == null ? "the selected position" : jobTitle)
                            + ". Log in to your student dashboard to view and download the PDF."
            );

            return success("Offer letter record created and student notified successfully");
        } catch (Exception e) {
            return error("Offer letter creation failed: " + e.getMessage());
        }
    }

    // =========================================================
    // GET OFFER LETTERS
    // =========================================================

    @GetMapping("/offer-letters")
    public List<Map<String, Object>> getOfferLetters() {

        return db.queryForList(
                """
                SELECT
                    o.student_id,
                    s.student_id AS studentId,
                    s.fullName AS studentName,
                    s.email AS studentEmail,
                    o.drive_id,
                    d.jobTitle,
                    d.package_offered,
                    d.location,
                    c.companyName,
                    o.Offer_date,
                    o.offer_status,
                    o.accepted_at,
                    o.admin_status,
                    o.admin_confirmed_at
                FROM offer_letters o
                INNER JOIN students s
                    ON o.student_id = s.id
                INNER JOIN placement_drives d
                    ON o.drive_id = d.drive_id
                INNER JOIN companies c
                    ON d.company_id = c.company_id
                WHERE EXISTS (
                    SELECT 1 FROM placement_rounds any_round
                    WHERE any_round.drive_id = o.drive_id
                )
                  AND EXISTS (
                    SELECT 1
                    FROM selections sel
                    INNER JOIN job_applications ja
                        ON ja.application_id = sel.application_id
                       AND ja.student_id = sel.student_id
                       AND ja.drive_id = sel.drive_id
                    WHERE sel.student_id = o.student_id
                      AND sel.drive_id = o.drive_id
                      AND UPPER(COALESCE(ja.application_status, 'APPLIED')) = 'SELECTED'
                  )
                  AND NOT EXISTS (
                    SELECT 1 FROM placement_rounds pr
                    WHERE pr.drive_id = o.drive_id
                      AND (pr.passing_marks IS NULL OR NOT EXISTS (
                          SELECT 1 FROM results r
                          WHERE r.student_id = o.student_id
                            AND r.drive_id = o.drive_id
                            AND r.round_id = pr.round_id
                          GROUP BY r.student_id, r.drive_id, r.round_id
                          HAVING MIN(r.marks) >= pr.passing_marks
                      ))
                )
                ORDER BY o.Offer_date DESC
                """
        );
    }

    // =========================================================
    // GET OFFER LETTERS FOR ONE STUDENT
    // =========================================================

    @GetMapping("/offer-letters/student/{studentId}")
    public ResponseEntity<?> getStudentOfferLetters(
            @PathVariable("studentId") Integer studentId) {
        if (studentId == null || studentId <= 0) {
            return ResponseEntity.badRequest().body(Map.of("message", "Valid student ID is required."));
        }
        try {
            List<Map<String, Object>> letters = db.queryForList(
                    """
                    SELECT
                        o.student_id,
                        s.student_id AS studentId,
                        s.fullName AS studentName,
                        s.email AS studentEmail,
                        o.drive_id,
                        d.jobTitle,
                        d.package_offered,
                        d.location,
                        c.companyName,
                        o.Offer_date,
                        o.offer_status,
                        o.accepted_at,
                        o.admin_status,
                        o.admin_confirmed_at
                    FROM offer_letters o
                    INNER JOIN students s ON o.student_id = s.id
                    INNER JOIN placement_drives d ON o.drive_id = d.drive_id
                    INNER JOIN companies c ON d.company_id = c.company_id
                    WHERE o.student_id = ?
                      AND EXISTS (
                          SELECT 1 FROM placement_rounds any_round
                          WHERE any_round.drive_id = o.drive_id
                      )
                      AND EXISTS (
                          SELECT 1
                          FROM selections sel
                          INNER JOIN job_applications ja
                              ON ja.application_id = sel.application_id
                             AND ja.student_id = sel.student_id
                             AND ja.drive_id = sel.drive_id
                          WHERE sel.student_id = o.student_id
                            AND sel.drive_id = o.drive_id
                            AND UPPER(COALESCE(ja.application_status, 'APPLIED')) = 'SELECTED'
                      )
                      AND NOT EXISTS (
                          SELECT 1 FROM placement_rounds pr
                          WHERE pr.drive_id = o.drive_id
                            AND (pr.passing_marks IS NULL OR NOT EXISTS (
                                SELECT 1 FROM results r
                                WHERE r.student_id = o.student_id
                                  AND r.drive_id = o.drive_id
                                  AND r.round_id = pr.round_id
                                GROUP BY r.student_id, r.drive_id, r.round_id
                                HAVING MIN(r.marks) >= pr.passing_marks
                            ))
                      )
                    ORDER BY o.Offer_date DESC
                    """,
                    studentId
            );
            return ResponseEntity.ok(letters);
        } catch (Exception e) {
            return ResponseEntity.internalServerError()
                    .body(Map.of("message", "Unable to load student offer letters."));
        }
    }

    // =========================================================
    // STUDENT ACCEPTS AN OFFER
    // =========================================================

    @PostMapping("/offer-letters/{studentId}/{driveId}/accept")
    @Transactional
    public Map<String, Object> acceptOffer(
            @PathVariable int studentId,
            @PathVariable int driveId) {

        try {
            Integer lockedStudent = db.queryForObject(
                    "SELECT id FROM students WHERE id = ? FOR UPDATE",
                    Integer.class, studentId
            );
            if (lockedStudent == null) return error("Student not found.");

            Integer alreadyPlaced = db.queryForObject(
                    """
                    SELECT COUNT(*) FROM students
                    WHERE id = ? AND placedCompany IS NOT NULL
                      AND TRIM(placedCompany) <> ''
                    """,
                    Integer.class, studentId
            );
            if (alreadyPlaced != null && alreadyPlaced > 0) {
                return error("You are already placed. You cannot accept another offer.");
            }

            List<Map<String, Object>> offers = db.queryForList(
                    """
                    SELECT c.companyName, d.package_offered
                    FROM offer_letters o
                    INNER JOIN placement_drives d ON d.drive_id = o.drive_id
                    INNER JOIN companies c ON c.company_id = d.company_id
                    WHERE o.student_id = ? AND o.drive_id = ?
                      AND o.offer_status = 'PENDING'
                    FOR UPDATE
                    """,
                    studentId, driveId
            );
            if (offers.isEmpty()) {
                return error("A valid pending offer for this student and drive was not found.");
            }

            Map<String, Object> offer = offers.get(0);

            int offerUpdated = db.update(
                    """
                    UPDATE offer_letters
                    SET offer_status = 'ACCEPTED',
                        accepted_at = CURRENT_TIMESTAMP,
                        admin_status = 'CONFIRMED',
                        admin_confirmed_at = CURRENT_TIMESTAMP
                    WHERE student_id = ? AND drive_id = ?
                      AND offer_status = 'PENDING'
                    """,
                    studentId, driveId
            );
            if (offerUpdated == 0) {
                return error("Unable to accept this offer. Please refresh and try again.");
            }

            int studentUpdated = db.update(
                    """
                    UPDATE students
                    SET placedCompany = ?, packageOffered = ?
                    WHERE id = ?
                      AND (placedCompany IS NULL OR TRIM(placedCompany) = '')
                    """,
                    offer.get("companyName"), offer.get("package_offered"), studentId
            );
            if (studentUpdated == 0) {
                throw new IllegalStateException("Student placement could not be updated.");
            }

            // Close all other applications and selections for this student.
            db.update(
                    """
                    UPDATE job_applications
                    SET application_status = 'REJECTED'
                    WHERE student_id = ? AND drive_id <> ?
                      AND UPPER(COALESCE(application_status, 'APPLIED')) <> 'REJECTED'
                    """,
                    studentId, driveId
            );
            db.update(
                    "DELETE FROM selections WHERE student_id = ? AND drive_id <> ?",
                    studentId, driveId
            );
            db.update(
                    """
                    UPDATE offer_letters SET offer_status = 'REJECTED'
                    WHERE student_id = ? AND drive_id <> ?
                      AND offer_status = 'PENDING'
                    """,
                    studentId, driveId
            );

            createStudentNotification(
                    studentId,
                    "Congratulations! You are placed",
                    "You accepted the offer from " + offer.get("companyName")
                            + ". Your final placement is confirmed. You cannot be placed in another drive."
            );

            Map<String, Object> response =
                    success("Offer accepted successfully. Your final placement is confirmed.");
            response.put("student_id", studentId);
            response.put("drive_id", driveId);
            response.put("companyName", offer.get("companyName"));
            response.put("packageOffered", offer.get("package_offered"));
            response.put("placementStatus", "Placed");
            return response;

        } catch (Exception e) {
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            return error("Offer acceptance failed: " + e.getMessage());
        }
    }

    // STUDENT REJECTS AN OFFER
    // =========================================================

    @PostMapping("/offer-letters/{studentId}/{driveId}/reject")
    @Transactional
    public Map<String, Object> rejectOffer(
            @PathVariable int studentId,
            @PathVariable int driveId) {

        try {
            Integer lockedStudent = db.queryForObject(
                    "SELECT id FROM students WHERE id = ? FOR UPDATE",
                    Integer.class,
                    studentId
            );
            if (lockedStudent == null) {
                return error("Student not found.");
            }

            Integer placed = db.queryForObject(
                    """
                    SELECT COUNT(*) FROM students
                    WHERE id = ? AND placedCompany IS NOT NULL
                      AND TRIM(placedCompany) <> ''
                    """,
                    Integer.class, studentId
            );
            if (placed != null && placed > 0) {
                return error("Your placement is already confirmed. This offer can no longer be changed.");
            }

            int updated = db.update(
                    "UPDATE offer_letters SET offer_status = 'REJECTED', accepted_at = NULL WHERE student_id = ? AND drive_id = ? AND admin_status = 'PENDING' AND offer_status <> 'REJECTED'",
                    studentId,
                    driveId
            );
            if (updated == 0) {
                return error("Offer not found or it cannot be rejected.");
            }

            return success("Offer rejected successfully.");

        } catch (Exception e) {
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            return error("Offer rejection failed: " + e.getMessage());
        }
    }

    // =========================================================
    // ADMIN: VIEW ACCEPTED OFFERS AWAITING CONFIRMATION
    // =========================================================

    @GetMapping("/admin/accepted-offers")
    public List<Map<String, Object>> getAcceptedOffers() {

        return db.queryForList(
                """
                SELECT
                    o.student_id,
                    s.student_id AS studentCode,
                    s.fullName AS studentName,
                    s.email AS studentEmail,
                    o.drive_id,
                    d.jobTitle,
                    d.package_offered,
                    d.location,
                    c.company_id,
                    c.companyName,
                    o.Offer_date,
                    o.offer_status,
                    o.accepted_at,
                    o.admin_status
                FROM offer_letters o
                INNER JOIN students s ON o.student_id = s.id
                INNER JOIN placement_drives d ON o.drive_id = d.drive_id
                INNER JOIN companies c ON d.company_id = c.company_id
                WHERE o.offer_status = 'ACCEPTED'
                  AND o.admin_status = 'PENDING'
                ORDER BY o.accepted_at DESC
                """
        );
    }

    // =========================================================
    // ADMIN: CONFIRM FINAL PLACEMENT
    // =========================================================

    @PostMapping("/admin/confirm-placement/{studentId}/{driveId}")
    @Transactional
    public Map<String, Object> confirmFinalPlacement(
            @PathVariable int studentId,
            @PathVariable int driveId) {

        try {
            Integer lockedStudent = db.queryForObject(
                    "SELECT id FROM students WHERE id = ? FOR UPDATE",
                    Integer.class,
                    studentId
            );
            if (lockedStudent == null) {
                return error("Student not found.");
            }

            Integer alreadyConfirmed = db.queryForObject(
                    "SELECT COUNT(*) FROM offer_letters WHERE student_id = ? AND admin_status = 'CONFIRMED'",
                    Integer.class,
                    studentId
            );
            if (alreadyConfirmed != null && alreadyConfirmed > 0) {
                return error("This student already has a confirmed final placement.");
            }

            List<Map<String, Object>> acceptedRows = db.queryForList(
                    """
                    SELECT c.companyName, d.package_offered
                    FROM offer_letters o
                    INNER JOIN placement_drives d ON d.drive_id = o.drive_id
                    INNER JOIN companies c ON c.company_id = d.company_id
                    WHERE o.student_id = ?
                      AND o.drive_id = ?
                      AND o.offer_status = 'ACCEPTED'
                      AND o.admin_status = 'PENDING'
                    FOR UPDATE
                    """,
                    studentId,
                    driveId
            );
            if (acceptedRows.isEmpty()) {
                return error("Only an accepted offer awaiting admin confirmation can be confirmed.");
            }

            Map<String, Object> acceptedOffer = acceptedRows.get(0);
            int updated = db.update(
                    "UPDATE offer_letters SET admin_status = 'CONFIRMED', admin_confirmed_at = CURRENT_TIMESTAMP WHERE student_id = ? AND drive_id = ? AND offer_status = 'ACCEPTED' AND admin_status = 'PENDING'",
                    studentId,
                    driveId
            );
            if (updated == 0) {
                return error("Unable to confirm placement.");
            }

            int studentUpdated = db.update(
                    "UPDATE students SET placedCompany = ?, packageOffered = ? WHERE id = ?",
                    acceptedOffer.get("companyName"),
                    acceptedOffer.get("package_offered"),
                    studentId
            );
            if (studentUpdated == 0) {
                throw new IllegalStateException("Student placement details could not be updated.");
            }

            createStudentNotification(
                    studentId,
                    "Final placement confirmed",
                    "Congratulations! Your final placement has been confirmed by the college administration."
            );

            Map<String, Object> response = success("Final placement confirmed successfully.");
            response.put("student_id", studentId);
            response.put("drive_id", driveId);
            response.put("companyName", acceptedOffer.get("companyName"));
            response.put("packageOffered", acceptedOffer.get("package_offered"));
            return response;

        } catch (Exception e) {
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            return error("Final placement confirmation failed: " + e.getMessage());
        }
    }

    // =========================================================
    // ADMIN: VIEW CONFIRMED FINAL PLACEMENTS
    // =========================================================

    @GetMapping("/admin/confirmed-placements")
    public List<Map<String, Object>> getConfirmedPlacements() {

        return db.queryForList(
                """
                SELECT
                    o.student_id,
                    s.student_id AS studentCode,
                    s.fullName AS studentName,
                    o.drive_id,
                    d.jobTitle,
                    c.companyName,
                    d.package_offered,
                    o.accepted_at,
                    o.admin_confirmed_at
                FROM offer_letters o
                INNER JOIN students s ON s.id = o.student_id
                INNER JOIN placement_drives d ON d.drive_id = o.drive_id
                INNER JOIN companies c ON c.company_id = d.company_id
                WHERE o.admin_status = 'CONFIRMED'
                ORDER BY o.admin_confirmed_at DESC
                """
        );
    }

    // =========================================================
    // DOWNLOAD OFFER LETTER AS PDF

    @GetMapping(value = "/offer-letters/{studentId}/{driveId}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> downloadOfferLetterPdfByPath(
            @PathVariable("studentId") Integer studentId,
            @PathVariable("driveId") Integer driveId) {
        return generateOfferLetterPdf(studentId, driveId);
    }

    @GetMapping(value = {"/offer-letters/download", "/offer-letters/pdf"}, produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> downloadOfferLetterPdfByQuery(
            @RequestParam(name = "studentId", required = false) Integer studentId,
            @RequestParam(name = "driveId", required = false) Integer driveId,
            @RequestParam(name = "student_id", required = false) Integer studentIdSnake,
            @RequestParam(name = "drive_id", required = false) Integer driveIdSnake) {
        Integer sid = studentId != null ? studentId : studentIdSnake;
        Integer did = driveId != null ? driveId : driveIdSnake;
        if (sid == null || did == null || sid <= 0 || did <= 0) {
            return ResponseEntity.badRequest()
                    .contentType(MediaType.TEXT_PLAIN)
                    .body("studentId and driveId (or student_id and drive_id) are required"
                            .getBytes(StandardCharsets.UTF_8));
        }
        return generateOfferLetterPdf(sid, did);
    }

    private ResponseEntity<byte[]> generateOfferLetterPdf(Integer studentId, Integer driveId) {
        try {
            if (studentId == null || driveId == null || studentId <= 0 || driveId <= 0) {
                return ResponseEntity.badRequest()
                        .contentType(MediaType.TEXT_PLAIN)
                        .body("Valid student ID and drive ID are required".getBytes(StandardCharsets.UTF_8));
            }

            List<Map<String, Object>> rows = db.queryForList(
                    """
                    SELECT
                        o.student_id,
                        o.drive_id,
                        o.Offer_date,
                        s.student_id AS studentCode,
                        s.fullName AS studentName,
                        s.email AS studentEmail,
                        c.companyName,
                        d.jobTitle,
                        d.package_offered,
                        d.location
                    FROM offer_letters o
                    INNER JOIN students s ON o.student_id = s.id
                    INNER JOIN placement_drives d ON o.drive_id = d.drive_id
                    INNER JOIN companies c ON d.company_id = c.company_id
                    WHERE o.student_id = ? AND o.drive_id = ?
                      AND EXISTS (
                          SELECT 1 FROM placement_rounds any_round
                          WHERE any_round.drive_id = o.drive_id
                      )
                      AND EXISTS (
                          SELECT 1
                          FROM selections sel
                          INNER JOIN job_applications ja
                              ON ja.application_id = sel.application_id
                             AND ja.student_id = sel.student_id
                             AND ja.drive_id = sel.drive_id
                          WHERE sel.student_id = o.student_id
                            AND sel.drive_id = o.drive_id
                            AND UPPER(COALESCE(ja.application_status, 'APPLIED')) = 'SELECTED'
                      )
                      AND NOT EXISTS (
                          SELECT 1 FROM placement_rounds pr
                          WHERE pr.drive_id = o.drive_id
                            AND (pr.passing_marks IS NULL OR NOT EXISTS (
                                SELECT 1 FROM results r
                                WHERE r.student_id = o.student_id
                                  AND r.drive_id = o.drive_id
                                  AND r.round_id = pr.round_id
                                GROUP BY r.student_id, r.drive_id, r.round_id
                                HAVING MIN(r.marks) >= pr.passing_marks
                            ))
                      )
                    LIMIT 1
                    """,
                    studentId, driveId
            );

            if (rows.isEmpty()) {
                return ResponseEntity.status(404)
                        .contentType(MediaType.TEXT_PLAIN)
                        .body("No offer letter exists for this student and placement drive."
                                .getBytes(StandardCharsets.UTF_8));
            }

            Map<String, Object> offer = rows.get(0);
            String studentName = pdfText(offer.get("studentName"));
            String studentCode = pdfText(offer.get("studentCode"));
            String companyName = pdfText(offer.get("companyName"));
            String jobTitle = pdfText(offer.get("jobTitle"));
            String offerDate = pdfText(offer.get("Offer_date"));
            String packageOffered = pdfText(offer.get("package_offered"));
            String location = pdfText(offer.get("location"));
            String email = pdfText(offer.get("studentEmail"));

            byte[] pdf = createSimplePdf(List.of(
                    companyName.toUpperCase(Locale.ROOT),
                    "OFFER LETTER",
                    "",
                    "Date: " + offerDate,
                    "",
                    "To,",
                    studentName,
                    "Email: " + email,
                    "",
                    "Subject: Offer of Employment - " + jobTitle,
                    "",
                    "Dear " + studentName + ",",
                    "",
                    "We are pleased to offer you the position of " + jobTitle + ",",
                    "at " + companyName + ".",
                    "",
                    "Company: " + companyName,
                    "Position: " + jobTitle,
                    "Package: " + packageOffered,
                    "Location: " + location,
                    "",
                    "Please contact the company for joining formalities, employment",
                    "terms, and any additional documents required.",
                    "",
                    "Congratulations on your selection.",
                    "",
                    "Regards,",
                    "HR / Authorized Signatory",
                    companyName
            ));

            String safeName = ("offer-letter-" + studentCode + "-" + driveId)
                    .replaceAll("[^A-Za-z0-9._-]", "_") + ".pdf";

            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + safeName + "\"")
                    .contentType(MediaType.APPLICATION_PDF)
                    .contentLength(pdf.length)
                    .body(pdf);
        } catch (Exception e) {
            return ResponseEntity.internalServerError()
                    .contentType(MediaType.TEXT_PLAIN)
                    .body(("Unable to generate offer letter PDF: " + e.getMessage())
                            .getBytes(StandardCharsets.UTF_8));
        }
    }

    private String pdfText(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    /*
     * Creates a small, dependency-free, one-page PDF document.
     */
    private byte[] createSimplePdf(List<String> lines) throws IOException {
        StringBuilder stream = new StringBuilder();
        stream.append("BT\n/F1 11 Tf\n50 790 Td\n14 TL\n");
        for (String line : lines) {
            String escaped = line.replace("\\", "\\\\")
                    .replace("(", "\\(")
                    .replace(")", "\\)")
                    .replaceAll("[^\\x20-\\x7E]", " ");
            stream.append("(").append(escaped).append(") Tj\nT*\n");
        }
        stream.append("ET");

        byte[] streamBytes = stream.toString().getBytes(StandardCharsets.US_ASCII);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        List<Integer> offsets = new java.util.ArrayList<>();
        writePdfAscii(out, "%PDF-1.4\n");

        offsets.add(out.size());
        writePdfAscii(out, "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n");

        offsets.add(out.size());
        writePdfAscii(out, "2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n");

        offsets.add(out.size());
        writePdfAscii(out, "3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>\nendobj\n");

        offsets.add(out.size());
        writePdfAscii(out, "4 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n");

        offsets.add(out.size());
        writePdfAscii(out, "5 0 obj\n<< /Length " + streamBytes.length + " >>\nstream\n");
        out.write(streamBytes);
        writePdfAscii(out, "\nendstream\nendobj\n");

        int xrefOffset = out.size();
        writePdfAscii(out, "xref\n0 6\n0000000000 65535 f \n");
        for (Integer offset : offsets) {
            writePdfAscii(out, String.format(java.util.Locale.ROOT, "%010d 00000 n \n", offset));
        }
        writePdfAscii(out, "trailer\n<< /Size 6 /Root 1 0 R >>\nstartxref\n"
                + xrefOffset + "\n%%EOF");
        return out.toByteArray();
    }

    private void writePdfAscii(ByteArrayOutputStream out, String value) throws IOException {
        out.write(value.getBytes(StandardCharsets.US_ASCII));
    }

    // =========================================================
    // INTERNAL HELPER: CREATE A STUDENT NOTIFICATION
    // =========================================================

    private void createStudentNotification(
            int studentDbId,
            String title,
            String message) {

        try {
            List<Map<String, Object>> students = db.queryForList(
                    """
                    SELECT student_id, fullName, email, mobile
                    FROM students
                    WHERE id = ?
                    """,
                    studentDbId
            );

            if (students.isEmpty()) {
                System.err.println("Notification skipped: student " + studentDbId + " not found.");
                return;
            }

            Map<String, Object> student = students.get(0);
            String studentCode = String.valueOf(student.get("student_id"));

            db.update(
                    """
                    INSERT INTO notifications
                    (
                        studentId, studentName, email, mobile, title, message,
                        isRead, sendEmail, sendMobile, emailStatus, mobileStatus, overallStatus
                    )
                    VALUES (?, ?, ?, ?, ?, ?, 0, 0, 0, 'Not Sent', 'Not Sent', 'Created')
                    """,
                    studentCode,
                    student.get("fullName"),
                    student.get("email"),
                    student.get("mobile"),
                    title,
                    message
            );
        } catch (Exception e) {
            // Do not fail a status update or offer-letter issue if notifications
            // have a database/schema problem. Log the problem for troubleshooting.
            System.err.println("Unable to create student notification: " + e.getMessage());
        }
    }

    // =========================================================
    // NOTIFICATIONS
    // =========================================================

    @GetMapping("/notifications")
    public List<Map<String, Object>> getNotifications() {

        try {

            return db.queryForList(
                    """
                    SELECT *
                    FROM notifications
                    ORDER BY id DESC
                    """
            );

        } catch (Exception e) {

            e.printStackTrace();

            return List.of();
        }
    }

    // =========================================================
    // CREATE NOTIFICATION
    // =========================================================

    @PostMapping("/notifications")
    public ResponseEntity<?> createNotification(
            @RequestBody Map<String, Object> body) {

        try {

            String notificationType =
                    value(body, "notificationType");

            String title =
                    value(body, "title");

            String message =
                    value(body, "message");

            if (title.isBlank()) {

                return ResponseEntity.badRequest()
                        .body(
                                Map.of(
                                        "message",
                                        "Notification title is required"
                                )
                        );
            }

            if (message.isBlank()) {

                return ResponseEntity.badRequest()
                        .body(
                                Map.of(
                                        "message",
                                        "Notification message is required"
                                )
                        );
            }

            // =====================================================
            // ALL STUDENTS
            // =====================================================

            if ("all".equalsIgnoreCase(notificationType)
                    || "all students".equalsIgnoreCase(notificationType)) {

                List<Map<String, Object>> students =
                        db.queryForList(
                                """
                                SELECT
                                    id,
                                    student_id,
                                    fullName,
                                    email,
                                    mobile
                                FROM students
                                ORDER BY id
                                """
                        );

                int count = 0;

                for (Map<String, Object> student : students) {

                    db.update(
                            """
                            INSERT INTO notifications
                            (
                                studentId,
                                studentName,
                                email,
                                mobile,
                                title,
                                message,
                                isRead,
                                sendEmail,
                                sendMobile,
                                emailStatus,
                                mobileStatus,
                                overallStatus
                            )
                            VALUES (?, ?, ?, ?, ?, ?, 0, 0, 0,
                                    'Not Sent',
                                    'Not Sent',
                                    'Created')
                            """,
                            student.get("student_id"),
                            student.get("fullName"),
                            student.get("email"),
                            student.get("mobile"),
                            title,
                            message
                    );

                    count++;
                }

                return ResponseEntity.ok(
                        Map.of(
                                "status",
                                "success",
                                "message",
                                "Notification sent to all students",
                                "count",
                                count
                        )
                );
            }

            // =====================================================
            // SELECTED STUDENTS
            // =====================================================

            if ("selected".equalsIgnoreCase(notificationType)
                    || "selected students".equalsIgnoreCase(notificationType)) {

                Object selectedStudents =
                        body.get("studentIds");

                if (!(selectedStudents instanceof List<?> studentIds)
                        || studentIds.isEmpty()) {

                    return ResponseEntity.badRequest()
                            .body(
                                    Map.of(
                                            "message",
                                            "Please select at least one student"
                                    )
                            );
                }

                int count = 0;

                for (Object studentIdObject : studentIds) {

                    String studentId =
                            String.valueOf(
                                    studentIdObject
                            ).trim();

                    if (studentId.isBlank()) {
                        continue;
                    }

                    List<Map<String, Object>> students =
                            db.queryForList(
                                    """
                                    SELECT
                                        id,
                                        student_id,
                                        fullName,
                                        email,
                                        mobile
                                    FROM students
                                    WHERE student_id = ?
                                    """,
                                    studentId
                            );

                    if (students.isEmpty()) {
                        continue;
                    }

                    Map<String, Object> student =
                            students.get(0);

                    db.update(
                            """
                            INSERT INTO notifications
                            (
                                studentId,
                                studentName,
                                email,
                                mobile,
                                title,
                                message,
                                isRead,
                                sendEmail,
                                sendMobile,
                                emailStatus,
                                mobileStatus,
                                overallStatus
                            )
                            VALUES (?, ?, ?, ?, ?, ?, 0, 0, 0,
                                    'Not Sent',
                                    'Not Sent',
                                    'Created')
                            """,
                            student.get("student_id"),
                            student.get("fullName"),
                            student.get("email"),
                            student.get("mobile"),
                            title,
                            message
                    );

                    count++;
                }

                if (count == 0) {

                    return ResponseEntity.badRequest()
                            .body(
                                    Map.of(
                                            "message",
                                            "No valid students were selected"
                                    )
                            );
                }

                return ResponseEntity.ok(
                        Map.of(
                                "status",
                                "success",
                                "message",
                                "Notification sent to selected students",
                                "count",
                                count
                        )
                );
            }

            return ResponseEntity.badRequest()
                    .body(
                            Map.of(
                                    "message",
                                    "Invalid notification type"
                            )
                    );

        } catch (Exception e) {

            e.printStackTrace();

            return ResponseEntity.internalServerError()
                    .body(
                            Map.of(
                                    "message",
                                    "Failed to create notification",
                                    "error",
                                    e.getMessage() == null
                                            ? "Unknown error"
                                            : e.getMessage()
                            )
                    );
        }
    }

    // =========================================================
    // GET STUDENT NOTIFICATIONS
    // =========================================================

    @GetMapping("/notifications/student/{studentId}")
    public List<Map<String, Object>> getStudentNotifications(
            @PathVariable String studentId) {

        try {

            return db.queryForList(
                    """
                    SELECT *
                    FROM notifications
                    WHERE studentId = ?
                       OR studentId = (
                           SELECT s.student_id
                           FROM students s
                           WHERE s.id = CASE
                               WHEN ? REGEXP '^[0-9]+$' THEN CAST(? AS UNSIGNED)
                               ELSE -1
                           END
                           LIMIT 1
                       )
                    ORDER BY id DESC
                    """,
                    studentId,
                    studentId,
                    studentId
            );

        } catch (Exception e) {

            e.printStackTrace();

            return List.of();
        }
    }

    // =========================================================
    // GET SINGLE NOTIFICATION
    // =========================================================

    @GetMapping("/notifications/{id}")
    public ResponseEntity<?> getNotification(
            @PathVariable Long id) {

        try {

            List<Map<String, Object>> result =
                    db.queryForList(
                            """
                            SELECT *
                            FROM notifications
                            WHERE id = ?
                            """,
                            id
                    );

            if (result.isEmpty()) {

                return ResponseEntity.notFound()
                        .build();
            }

            return ResponseEntity.ok(
                    result.get(0)
            );

        } catch (Exception e) {

            e.printStackTrace();

            return ResponseEntity.internalServerError()
                    .body(
                            Map.of(
                                    "message",
                                    "Failed to get notification"
                            )
                    );
        }
    }

    // =========================================================
    // MARK NOTIFICATION AS READ
    // =========================================================

    @PutMapping("/notifications/{id}/read")
    public ResponseEntity<?> markNotificationAsRead(
            @PathVariable Long id) {

        try {

            int updated =
                    db.update(
                            """
                            UPDATE notifications
                            SET isRead = 1
                            WHERE id = ?
                            """,
                            id
                    );

            if (updated == 0) {

                return ResponseEntity.notFound()
                        .build();
            }

            return ResponseEntity.ok(
                    Map.of(
                            "status",
                            "success",
                            "message",
                            "Notification marked as read"
                    )
            );

        } catch (Exception e) {

            e.printStackTrace();

            return ResponseEntity.internalServerError()
                    .body(
                            Map.of(
                                    "message",
                                    "Failed to mark notification as read"
                            )
                    );
        }
    }

    // =========================================================
    // MARK ALL STUDENT NOTIFICATIONS AS READ
    // =========================================================

    @PutMapping("/notifications/student/{studentId}/read-all")
    public ResponseEntity<?> markAllStudentNotificationsAsRead(
            @PathVariable String studentId) {

        try {

            int updated =
                    db.update(
                            """
                            UPDATE notifications
                            SET isRead = 1
                            WHERE studentId = ?
                               OR studentId = (
                                   SELECT s.student_id
                                   FROM students s
                                   WHERE s.id = CASE
                                       WHEN ? REGEXP '^[0-9]+$' THEN CAST(? AS UNSIGNED)
                                       ELSE -1
                                   END
                                   LIMIT 1
                               )
                            """,
                            studentId,
                            studentId,
                            studentId
                    );

            return ResponseEntity.ok(
                    Map.of(
                            "status",
                            "success",
                            "message",
                            "All notifications marked as read",
                            "count",
                            updated
                    )
            );

        } catch (Exception e) {

            e.printStackTrace();

            return ResponseEntity.internalServerError()
                    .body(
                            Map.of(
                                    "message",
                                    "Failed to mark all notifications as read"
                            )
                    );
        }
    }

    // =========================================================
    // DELETE NOTIFICATION
    // =========================================================

    @DeleteMapping("/notifications/{id}")
    public ResponseEntity<?> deleteNotification(
            @PathVariable Long id) {

        try {

            int deleted =
                    db.update(
                            """
                            DELETE FROM notifications
                            WHERE id = ?
                            """,
                            id
                    );

            if (deleted == 0) {

                return ResponseEntity.notFound()
                        .build();
            }

            return ResponseEntity.ok(
                    Map.of(
                            "status",
                            "success",
                            "message",
                            "Notification deleted"
                    )
            );

        } catch (Exception e) {

            e.printStackTrace();

            return ResponseEntity.internalServerError()
                    .body(
                            Map.of(
                                    "message",
                                    "Failed to delete notification"
                            )
                    );
        }
    }

    // =========================================================
    // HELPER: VALUE
    // =========================================================

    private String value(
            Map<String, Object> body,
            String key) {

        Object value =
                body.get(key);

        return value == null
                ? ""
                : String.valueOf(value).trim();
    }

    private String emptyToNull(String value) {

        return value == null || value.isBlank()
                ? null
                : value.trim();
    }

    // =========================================================
    // HELPER: SUCCESS
    // =========================================================

    private Map<String, Object> success(
            String message) {

        Map<String, Object> response =
                new HashMap<>();

        response.put(
                "status",
                "success"
        );

        response.put(
                "message",
                message
        );

        return response;
    }

    // =========================================================
    // HELPER: ERROR
    // =========================================================

    private Map<String, Object> error(
            String message) {

        Map<String, Object> response =
                new HashMap<>();

        response.put(
                "status",
                "error"
        );

        response.put(
                "message",
                message
        );

        return response;
    }
}