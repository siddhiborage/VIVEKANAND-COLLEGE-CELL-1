package com.vivekanand.placement;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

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

    private final Map<String, String> resetOtpStore =
            new ConcurrentHashMap<>();

    private final Map<String, Long> resetOtpExpiry =
            new ConcurrentHashMap<>();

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
                    md.digest(password.getBytes());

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

        Integer maxId =
                db.queryForObject(
                        "SELECT COALESCE(MAX(id), 0) FROM students",
                        Integer.class
                );

        int next =
                (maxId == null ? 1 : maxId + 1);

        return String.format(
                "STU%03d",
                next
        );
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

            String passwordHash =
                    hashPassword(password);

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
                    passwordHash,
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
                            department
                        FROM students
                        WHERE username = ?
                        AND passwordHash = ?
                        """,
                        new Object[]{
                                username,
                                hashPassword(password)
                        }
                );

        if (rows.isEmpty()) {

            return error(
                    "Invalid student username or password"
            );
        }

        Map<String, Object> student =
                rows.get(0);

        Integer studentDbId =
                ((Number) student.get("id")).intValue();

        Object storedStudentId =
                student.get("student_id");

        String studentId;

        if (storedStudentId instanceof Number number) {

            studentId =
                    String.format(
                            "STU%03d",
                            number.intValue()
                    );

        } else if (storedStudentId != null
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

        return db.queryForList(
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
                ORDER BY id DESC
                """
        );
    }

    // =========================================================
    // GET SINGLE STUDENT
    // =========================================================

    @GetMapping("/students/{id}")
    public Map<String, Object> getStudent(
            @PathVariable int id) {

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

        Map<String, Object> student =
                rows.get(0);

        Object studentId =
                student.get("student_id");

        if (studentId == null
                || String.valueOf(studentId).isBlank()) {

            studentId =
                    String.format(
                            "STU%03d",
                            id
                    );
        }

        student.put("student_id", studentId);
        student.put("studentId", studentId);

        // placementStatus is not stored in the current students table.
        // Keep a safe default for the student dashboard.
        if (!student.containsKey("placementStatus") || student.get("placementStatus") == null) {
            student.put("placementStatus", "Not Placed");
        }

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
// COMPANY REGISTRATION
// =========================================================

@PostMapping("/auth/company-register")
public Map<String, Object> companyRegister(
        @RequestBody Map<String, Object> body) {

    try {

        String companyName = value(body, "companyName");
        String email = value(body, "email");
        String phone = value(body, "phone");
        String website = value(body, "website");
        String industry = value(body, "industry");
        String location = value(body, "location");

        if (companyName == null || companyName.isBlank()
                || email == null || email.isBlank()
                || phone == null || phone.isBlank()
                || website == null || website.isBlank()
                || industry == null || industry.isBlank()
                || location == null || location.isBlank()) {

            return error(
                    "All company registration fields are required"
            );
        }

        Integer count =
                db.queryForObject(
                        """
                        SELECT COUNT(*)
                        FROM companies
                        WHERE email = ?
                           OR companyName = ?
                        """,
                        Integer.class,
                        email,
                        companyName
                );

        if (count != null && count > 0) {
            return error("Company already exists");
        }

        db.update(
                """
                INSERT INTO companies
                (
                    companyName,
                    email,
                    phone,
                    website,
                    industry,
                    location
                )
                VALUES (?, ?, ?, ?, ?, ?)
                """,
                companyName,
                email,
                phone,
                website,
                industry,
                location
        );

        Integer companyId =
                db.queryForObject(
                        "SELECT company_id FROM companies WHERE email = ?",
                        Integer.class,
                        email
                );

        Map<String, Object> company =
                new HashMap<>();

        company.put("company_id", companyId);
        company.put("companyId", companyId);
        company.put("companyName", companyName);
        company.put("email", email);
        company.put("phone", phone);
        company.put("website", website);
        company.put("industry", industry);
        company.put("location", location);
        company.put("username", "");
        company.put("description", "");

        Map<String, Object> response =
                success(
                        "Company registered successfully"
                );

        response.put("company", company);

        return response;

    } catch (Exception e) {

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
                                h.fullName AS hrName,
                                h.email AS hrEmail,
                                h.username,
                                c.company_id,
                                c.companyName,
                                c.email,
                                c.phone,
                                c.website,
                                c.type,
                                c.location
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

            Map<String, Object> companyUser =
                    rows.get(0);

            companyUser.put(
                    "id",
                    companyUser.get("company_id")
            );

            companyUser.put(
                    "companyId",
                    companyUser.get("company_id")
            );

            Map<String, Object> response =
                    new HashMap<>();

            response.put(
                    "status",
                    "success"
            );

            response.put(
                    "message",
                    "Company HR login successful"
            );

            response.put(
                    "role",
                    "company"
            );

            response.put(
                    "user",
                    companyUser
            );

            return response;

        } catch (Exception e) {

            return error(
                    "Company login failed: "
                            + e.getMessage()
            );
        }
    }

    // =========================================================
    // FORGOT PASSWORD - GENERATE OTP
    // =========================================================

    @PostMapping("/auth/forgot-password")
    public Map<String, Object> forgotPassword(
            @RequestBody Map<String, Object> body) {

        try {

            String email = value(body, "email").trim();
            String role = value(body, "role").trim().toLowerCase();

            if (email.isBlank()) {
                return error("Email is required");
            }

            if (role.isBlank()) {
                role = "student";
            }

            String table;

            if ("student".equals(role)) {
                table = "students";
            } else if ("admin".equals(role)) {
                table = "admins";
            } else if ("company".equals(role)) {
                table = "hr";
            } else {
                return error("Invalid role");
            }

            Integer count = db.queryForObject(
                    "SELECT COUNT(*) FROM " + table +
                    " WHERE LOWER(TRIM(email)) = LOWER(TRIM(?))",
                    Integer.class,
                    email
            );

            if (count == null || count == 0) {
                return error("Email not found");
            }

            String otp =
                    String.format(
                            "%06d",
                            new java.util.Random().nextInt(1000000)
                    );

            String key = role + ":" + email.toLowerCase();

            resetOtpStore.put(key, otp);

            resetOtpExpiry.put(
                    key,
                    System.currentTimeMillis()
                            + TimeUnit.MINUTES.toMillis(10)
            );

            System.out.println("=================================");
            System.out.println("PASSWORD RESET OTP");
            System.out.println("Role: " + role);
            System.out.println("Email: " + email);
            System.out.println("OTP: " + otp);
            System.out.println("Valid for 10 minutes");
            System.out.println("=================================");

            return success(
                    "OTP generated successfully. Check backend console for OTP."
            );

        } catch (Exception e) {

            return error(
                    "Unable to generate OTP: "
                            + e.getMessage()
            );
        }
    }

    // =========================================================
    // RESET PASSWORD
    // =========================================================

    @PostMapping("/auth/reset-password")
    public Map<String, Object> resetPassword(
            @RequestBody Map<String, Object> body) {

        try {

            String email = value(body, "email").trim();
            String otp = value(body, "otp").trim();

            String newPassword =
                    value(body, "newPassword");

            if (newPassword.isBlank()) {
                newPassword =
                        value(body, "password");
            }

            String role =
                    value(body, "role")
                            .trim()
                            .toLowerCase();

            if (email.isBlank()
                    || otp.isBlank()
                    || newPassword.isBlank()) {

                return error(
                        "Email, OTP and new password are required"
                );
            }

            if (newPassword.length() < 6) {
                return error(
                        "Password must contain at least 6 characters"
                );
            }

            if (role.isBlank()) {
                role = "student";
            }

            String table;

            if ("student".equals(role)) {
                table = "students";
            } else if ("admin".equals(role)) {
                table = "admins";
            } else if ("company".equals(role)) {
                table = "hr";
            } else {
                return error("Invalid role");
            }

            String key =
                    role + ":" + email.toLowerCase();

            String storedOtp =
                    resetOtpStore.get(key);

            Long expiry =
                    resetOtpExpiry.get(key);

            if (storedOtp == null) {
                return error(
                        "OTP not found. Please request a new OTP."
                );
            }

            if (expiry == null
                    || System.currentTimeMillis() > expiry) {

                resetOtpStore.remove(key);
                resetOtpExpiry.remove(key);

                return error(
                        "OTP has expired. Please request a new OTP."
                );
            }

            if (!storedOtp.equals(otp)) {
                return error("Invalid OTP");
            }

            int affected =
                    db.update(
                            "UPDATE " + table +
                            " SET passwordHash = ? " +
                            "WHERE LOWER(TRIM(email)) = LOWER(TRIM(?))",
                            hashPassword(newPassword),
                            email
                    );

            if (affected == 0) {
                return error("Account not found");
            }

            resetOtpStore.remove(key);
            resetOtpExpiry.remove(key);

            return success(
                    "Password changed successfully"
            );

        } catch (Exception e) {

            return error(
                    "Password reset failed: "
                            + e.getMessage()
            );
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
                    industry,
                    email,
                    phone,
                    website,
                    type,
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
                                industry,
                                email,
                                phone,
                                website,
                                type,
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

        String companyName = value(body, "companyName");
        String email = value(body, "email");
        String phone = value(body, "phone");
        String website = value(body, "website");
        String type = value(body, "type");
        String industry = value(body, "industry");
        String location = value(body, "location");
        String username = value(body, "username");
        String description = value(body, "description");

        // If type is not sent, use industry
        if (type.isBlank() && !industry.isBlank()) {
            type = industry;
        }

        // If industry is not sent, use type
        if (industry.isBlank() && !type.isBlank()) {
            industry = type;
        }

        if (companyName.isBlank()
                || email.isBlank()
                || phone.isBlank()
                || website.isBlank()
                || industry.isBlank()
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

        if (existing == null || existing == 0) {
            return error("Company not found");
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

        if (duplicate != null && duplicate > 0) {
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
                    industry = ?,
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

            Integer studentId =
                    Integer.parseInt(
                            value(body, "student_id")
                    );

            Integer driveId =
                    Integer.parseInt(
                            value(body, "drive_id")
                    );

            Integer approvedCount =
                    db.queryForObject(
                            """
                            SELECT COUNT(*)
                            FROM placement_drives
                            WHERE drive_id = ?
                              AND approval_status = 'APPROVED'
                            """,
                            Integer.class,
                            driveId
                    );

            if (approvedCount == null || approvedCount == 0) {

                return error(
                        "This placement drive is not approved by admin"
                );
            }

            Integer count =
                    db.queryForObject(
                            """
                            SELECT COUNT(*)
                            FROM job_applications
                            WHERE student_id = ?
                              AND drive_id = ?
                            """,
                            Integer.class,
                            studentId,
                            driveId
                    );

            if (count != null && count > 0) {

                return error(
                        "Student has already applied for this drive"
                );
            }

            db.update(
                    """
                    INSERT INTO job_applications
                    (
                        student_id,
                        drive_id,
                        application_status
                    )
                    VALUES (?, ?, 'APPLIED')
                    """,
                    studentId,
                    driveId
            );

            return success(
                    "Application submitted successfully"
            );

        } catch (Exception e) {

            return error(
                    "Application failed: "
                            + e.getMessage()
            );
        }
    }

@GetMapping("/applications")
public Map<String, Object> getApplications() {

    List<Map<String, Object>> applications =
            db.queryForList(
                    """
                    SELECT
                        a.application_id AS id,
                        a.student_id,
                        s.student_id AS studentId,
                        s.fullName AS fullName,
                        s.email AS email,
                        s.department AS department,
                        c.companyName AS companyName,
                        d.jobTitle AS jobTitle,
                        d.jobType AS jobType,
                        a.application_status AS applicationStatus
                    FROM job_applications a
                    INNER JOIN students s
                        ON a.student_id = s.id
                    INNER JOIN placement_drives d
                        ON a.drive_id = d.drive_id
                    INNER JOIN companies c
                        ON d.company_id = c.company_id
                    ORDER BY a.application_id DESC
                    """,
                    new Object[]{}
            );

    return Map.of(
            "status", "success",
            "applications", applications
    );
}
// =========================================================
// GET COMPANY STUDENT APPLICATIONS
// =========================================================

@GetMapping("/applications/company/{companyId}")
public List<Map<String, Object>> getCompanyApplications(
        @PathVariable int companyId) {

    try {

        return db.queryForList(
                """
                SELECT
                    a.application_id,
                    a.student_id,
                    s.student_id AS studentId,
                    s.fullName AS studentName,
                    s.email AS studentEmail,
                    s.mobile,
                    s.course,
                    s.department,
                    a.drive_id,
                    d.jobTitle,
                    d.jobType,
                    d.drive_Date,
                    d.package_offered,
                    c.companyName,
                    a.application_status AS applicationStatus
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

    } catch (Exception e) {

        e.printStackTrace();
        return List.of();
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
    // UPDATE APPLICATION STATUS
    // =========================================================

    @PutMapping("/applications/{applicationId}/status")
    public Map<String, Object> updateApplicationStatus(
            @PathVariable int applicationId,
            @RequestBody Map<String, Object> body) {

        try {
            String status = value(body, "status").toUpperCase();

            if (!List.of("APPLIED", "SHORTLISTED", "REJECTED", "SELECTED")
                    .contains(status)) {
                return error("Invalid application status");
            }

            Integer count = db.queryForObject(
                    "SELECT COUNT(*) FROM job_applications WHERE application_id = ?",
                    Integer.class,
                    applicationId
            );

            if (count == null || count == 0) {
                return error("Application not found");
            }

            int affected = db.update(
                    "UPDATE job_applications SET application_status = ? WHERE application_id = ?",
                    status,
                    applicationId
            );

            if (affected == 0) {
                return error("Application status could not be updated");
            }

            if ("SELECTED".equals(status)) {
                Map<String, Object> app = db.queryForMap(
                        """
                        SELECT a.application_id, a.student_id, a.drive_id, d.company_id
                        FROM job_applications a
                        INNER JOIN placement_drives d ON a.drive_id = d.drive_id
                        WHERE a.application_id = ?
                        """,
                        applicationId
                );

                Integer existing = db.queryForObject(
                        "SELECT COUNT(*) FROM selections WHERE application_id = ?",
                        Integer.class,
                        applicationId
                );

                if (existing == null || existing == 0) {
                    db.update(
                            """
                            INSERT INTO selections
                                (application_id, student_id, company_id, drive_id)
                            VALUES (?, ?, ?, ?)
                            """,
                            applicationId,
                            app.get("student_id"),
                            app.get("company_id"),
                            app.get("drive_id")
                    );
                }
            }

            return success("Application status updated successfully");

        } catch (Exception e) {
            return error("Application status update failed: " + e.getMessage());
        }
    }

    // =========================================================
    // CREATE PLACEMENT ROUND - COMPANY ONLY
    // =========================================================

    @PostMapping("/placement-rounds")
    public Map<String, Object> createPlacementRound(
            @RequestBody Map<String, Object> body) {
        try {
            String roundName = value(body, "round_name").trim();
            if (roundName.isBlank()) {
                return error("Round name is required");
            }
            String driveIdText = value(body, "drive_id").trim();
            String companyIdText = value(body, "company_id").trim();
            if (driveIdText.isBlank() || companyIdText.isBlank()) {
                return error("Placement drive ID and company ID are required. Please refresh and log in again.");
            }
            Integer driveId = Integer.valueOf(driveIdText);
            Integer companyId = Integer.valueOf(companyIdText);
            if (driveId <= 0 || companyId <= 0) {
                return error("Select a valid placement drive and company.");
            }

            Integer ownership = db.queryForObject("""
                    SELECT COUNT(*) FROM placement_drives
                    WHERE drive_id = ? AND company_id = ?
                    """, Integer.class, driveId, companyId);
            if (ownership == null || ownership == 0) {
                return error("This company does not own the selected placement drive");
            }

            Integer duplicate = db.queryForObject("""
                    SELECT COUNT(*) FROM placement_rounds
                    WHERE drive_id = ? AND LOWER(TRIM(round_name)) = LOWER(TRIM(?))
                    """, Integer.class, driveId, roundName);
            if (duplicate != null && duplicate > 0) {
                return error("This round already exists for the selected drive");
            }

            // A round belongs to the drive, not to one student's application.
            // application_id is kept NULL for compatibility with the existing table.
            db.update("""
                    INSERT INTO placement_rounds (round_name, application_id, drive_id)
                    VALUES (?, NULL, ?)
                    """, roundName, driveId);

            return success("Placement round created successfully");
        } catch (NumberFormatException e) {
            return error("Select a valid placement drive and company");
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
                    r.drive_id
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
                    r.drive_id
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
    // CREATE RESULT
    // =========================================================

    @PostMapping("/results")
    public Map<String, Object> createResult(
            @RequestBody Map<String, Object> body) {

        try {

            Integer studentId =
                    Integer.parseInt(
                            value(body, "student_id")
                    );

            Integer driveId =
                    Integer.parseInt(
                            value(body, "drive_id")
                    );

            Integer roundId =
                    Integer.parseInt(
                            value(body, "round_id")
                    );

            Integer marks =
                    Integer.parseInt(
                            value(body, "marks")
                    );

            db.update(
                    """
                    INSERT INTO results
                    (
                        student_id,
                        drive_id,
                        round_id,
                        marks
                    )
                    VALUES (?, ?, ?, ?)
                    """,
                    studentId,
                    driveId,
                    roundId,
                    marks
            );

            return success(
                    "Result saved successfully"
            );

        } catch (Exception e) {

            return error(
                    "Result save failed: "
                            + e.getMessage()
            );
        }
    }

    // =========================================================
    // GET RESULTS
    // =========================================================

    @GetMapping("/results")
    public List<Map<String, Object>> getResults() {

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
                    r.marks
                FROM results r
                INNER JOIN students s
                    ON r.student_id = s.id
                INNER JOIN placement_drives d
                    ON r.drive_id = d.drive_id
                INNER JOIN placement_rounds pr
                    ON r.round_id = pr.round_id
                ORDER BY r.student_id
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
                INNER JOIN students st
                    ON s.student_id = st.id
                INNER JOIN companies c
                    ON s.company_id = c.company_id
                INNER JOIN placement_drives d
                    ON s.drive_id = d.drive_id
                ORDER BY s.application_id DESC
                """
        );
    }

    // =========================================================
    // CREATE OFFER LETTER
    // =========================================================

    @PostMapping("/offer-letters")
    public Map<String, Object> createOfferLetter(
            @RequestBody Map<String, Object> body) {

        try {
            Integer studentId = Integer.parseInt(value(body, "student_id"));
            Integer driveId = Integer.parseInt(value(body, "drive_id"));
            String offerDate = value(body, "Offer_date");

            Integer selected = db.queryForObject(
                    """
                    SELECT COUNT(*)
                    FROM job_applications
                    WHERE student_id = ?
                      AND drive_id = ?
                      AND application_status = 'SELECTED'
                    """,
                    Integer.class, studentId, driveId
            );

            if (selected == null || selected == 0) {
                return error("Offer letter can be generated only for a selected student");
            }

            Integer duplicate = db.queryForObject(
                    "SELECT COUNT(*) FROM offer_letters WHERE student_id = ? AND drive_id = ?",
                    Integer.class, studentId, driveId
            );

            if (duplicate != null && duplicate > 0) {
                return error("Offer letter has already been generated for this student");
            }

            db.update(
                    """
                    INSERT INTO offer_letters (student_id, drive_id, Offer_date)
                    VALUES (?, ?, ?)
                    """,
                    studentId, driveId, Date.valueOf(offerDate)
            );

            return success("Offer letter generated successfully");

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
                    o.drive_id,
                    d.jobTitle,
                    d.package_offered,
                    d.company_id AS companyId,
                    c.companyName,
                    o.Offer_date
                FROM offer_letters o
                INNER JOIN students s
                    ON o.student_id = s.id
                INNER JOIN placement_drives d
                    ON o.drive_id = d.drive_id
                INNER JOIN companies c
                    ON d.company_id = c.company_id
                ORDER BY o.Offer_date DESC
                """
        );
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
    // SEND PLACEMENT DRIVE REMINDER TO APPLICANTS
    // =========================================================

    @PostMapping("/placement-drives/{driveId}/remind-applicants")
    public ResponseEntity<?> remindPlacementDriveApplicants(
            @PathVariable int driveId) {

        try {

            List<Map<String, Object>> drives =
                    db.queryForList(
                            """
                            SELECT
                                d.drive_id,
                                d.jobTitle,
                                d.drive_Date,
                                c.companyName
                            FROM placement_drives d
                            INNER JOIN companies c
                                ON d.company_id = c.company_id
                            WHERE d.drive_id = ?
                            """,
                            driveId
                    );

            if (drives.isEmpty()) {
                return ResponseEntity.badRequest()
                        .body(Map.of(
                                "status", "error",
                                "message", "Placement drive not found"
                        ));
            }

            Map<String, Object> drive = drives.get(0);

            String jobTitle = String.valueOf(drive.get("jobTitle"));
            String companyName = String.valueOf(drive.get("companyName"));
            String driveDate = String.valueOf(drive.get("drive_Date"));

            List<Map<String, Object>> applicants =
                    db.queryForList(
                            """
                            SELECT DISTINCT
                                s.id,
                                s.student_id,
                                s.fullName,
                                s.email,
                                s.mobile
                            FROM job_applications ja
                            INNER JOIN students s
                                ON ja.student_id = s.id
                            WHERE ja.drive_id = ?
                            ORDER BY s.id
                            """,
                            driveId
                    );

            if (applicants.isEmpty()) {
                return ResponseEntity.badRequest()
                        .body(Map.of(
                                "status", "error",
                                "message", "No students have applied for this placement drive"
                        ));
            }

            String title = "Placement Drive Reminder";

            String message =
                    "Reminder: Your placement drive for "
                    + jobTitle
                    + " at "
                    + companyName
                    + " is scheduled on "
                    + driveDate
                    + ". Please be prepared and attend the drive.";

            int count = 0;

            for (Map<String, Object> student : applicants) {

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
                        VALUES
                        (?, ?, ?, ?, ?, ?,
                         0, 0, 0,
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
                            "status", "success",
                            "message", "Reminder sent to students who applied for this drive",
                            "count", count
                    )
            );

        } catch (Exception e) {

            e.printStackTrace();

            return ResponseEntity.internalServerError()
                    .body(Map.of(
                            "status", "error",
                            "message", "Failed to send reminder",
                            "error", e.getMessage() == null
                                    ? "Unknown error"
                                    : e.getMessage()
                    ));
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
                    ORDER BY id DESC
                    """,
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
                            """,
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
    // DEPARTMENT MANAGEMENT
    // =========================================================

    @GetMapping("/departments")
    public List<Map<String, Object>> getDepartments() {

        return db.queryForList(
                """
                SELECT
                    department_id,
                    department_name
                FROM departments
                ORDER BY department_name ASC
                """
        );
    }

    @PostMapping("/departments")
    public Map<String, Object> addDepartment(
            @RequestBody Map<String, Object> body) {

        try {

            String departmentName =
                    value(body, "department_name");

            if (departmentName.isBlank()) {
                return error("Department name is required");
            }

            Integer count =
                    db.queryForObject(
                            "SELECT COUNT(*) FROM departments WHERE department_name = ?",
                            Integer.class,
                            departmentName
                    );

            if (count != null && count > 0) {
                return error("Department already exists");
            }

            db.update(
                    "INSERT INTO departments (department_name) VALUES (?)",
                    departmentName
            );

            return success("Department added successfully");

        } catch (Exception e) {
            return error("Department creation failed: " + e.getMessage());
        }
    }

    @DeleteMapping("/departments/{id}")
    public Map<String, Object> deleteDepartment(
            @PathVariable int id) {

        try {

            int affected =
                    db.update(
                            "DELETE FROM departments WHERE department_id = ?",
                            id
                    );

            if (affected == 0) {
                return error("Department not found");
            }

            return success("Department deleted successfully");

        } catch (Exception e) {
            return error("Department deletion failed: " + e.getMessage());
        }
    }

    // =========================================================
    // COURSE MANAGEMENT
    // =========================================================

    @GetMapping("/courses")
    public List<Map<String, Object>> getCourses() {

        return db.queryForList(
                """
                SELECT
                    c.course_id,
                    c.course_name,
                    c.department_id,
                    d.department_name
                FROM courses c
                INNER JOIN departments d
                    ON c.department_id = d.department_id
                ORDER BY c.course_name ASC
                """
        );
    }

    @PostMapping("/courses")
    public Map<String, Object> addCourse(
            @RequestBody Map<String, Object> body) {

        try {

            String courseName =
                    value(body, "course_name");

            String departmentIdText =
                    value(body, "department_id");

            if (courseName.isBlank()) {
                return error("Course name is required");
            }

            if (departmentIdText.isBlank()) {
                return error("Department is required");
            }

            Integer departmentId;

            try {
                departmentId = Integer.parseInt(departmentIdText);
            } catch (NumberFormatException e) {
                return error("Invalid department ID");
            }

            Integer departmentCount =
                    db.queryForObject(
                            "SELECT COUNT(*) FROM departments WHERE department_id = ?",
                            Integer.class,
                            departmentId
                    );

            if (departmentCount == null || departmentCount == 0) {
                return error("Department not found");
            }

            Integer courseCount =
                    db.queryForObject(
                            "SELECT COUNT(*) FROM courses WHERE course_name = ? AND department_id = ?",
                            Integer.class,
                            courseName,
                            departmentId
                    );

            if (courseCount != null && courseCount > 0) {
                return error("Course already exists in this department");
            }

            db.update(
                    "INSERT INTO courses (course_name, department_id) VALUES (?, ?)",
                    courseName,
                    departmentId
            );

            return success("Course added successfully");

        } catch (Exception e) {
            return error("Course creation failed: " + e.getMessage());
        }
    }

    @DeleteMapping("/courses/{id}")
    public Map<String, Object> deleteCourse(
            @PathVariable int id) {

        try {

            int affected =
                    db.update(
                            "DELETE FROM courses WHERE course_id = ?",
                            id
                    );

            if (affected == 0) {
                return error("Course not found");
            }

            return success("Course deleted successfully");

        } catch (Exception e) {
            return error("Course deletion failed: " + e.getMessage());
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