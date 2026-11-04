package com.vivekanand.placement;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class CourseDepartmentController {
    private final JdbcTemplate db;

    public CourseDepartmentController(JdbcTemplate db) {
        this.db = db;
    }

    @GetMapping("/departments")
    public List<Map<String, Object>> getDepartments() {
        return db.queryForList("SELECT department_id, department_name FROM departments ORDER BY department_name ASC");
    }

    @PostMapping("/departments")
    public Map<String, Object> addDepartment(@RequestBody Map<String, Object> body) {
        try {
            String name = value(body, "department_name");
            if (name.isBlank()) return result("error", "Department name is required");
            Integer count = db.queryForObject("SELECT COUNT(*) FROM departments WHERE department_name = ?", Integer.class, name);
            if (count != null && count > 0) return result("error", "Department already exists");
            db.update("INSERT INTO departments (department_name) VALUES (?)", name);
            return result("success", "Department added successfully");
        } catch (Exception e) {
            return result("error", "Department creation failed: " + e.getMessage());
        }
    }

    @DeleteMapping("/departments/{id}")
    public Map<String, Object> deleteDepartment(@PathVariable int id) {
        try {
            int affected = db.update("DELETE FROM departments WHERE department_id = ?", id);
            return affected == 0 ? result("error", "Department not found") : result("success", "Department deleted successfully");
        } catch (Exception e) {
            return result("error", "Department deletion failed: " + e.getMessage());
        }
    }

    @GetMapping("/courses")
    public List<Map<String, Object>> getCourses() {
        return db.queryForList("SELECT c.course_id, c.course_name, c.department_id, d.department_name FROM courses c INNER JOIN departments d ON c.department_id = d.department_id ORDER BY c.course_name ASC");
    }

    @PostMapping("/courses")
    public Map<String, Object> addCourse(@RequestBody Map<String, Object> body) {
        try {
            String name = value(body, "course_name");
            String departmentText = value(body, "department_id");
            if (name.isBlank()) return result("error", "Course name is required");
            if (departmentText.isBlank()) return result("error", "Department is required");
            int departmentId;
            try { departmentId = Integer.parseInt(departmentText); }
            catch (NumberFormatException e) { return result("error", "Invalid department ID"); }
            Integer deptCount = db.queryForObject("SELECT COUNT(*) FROM departments WHERE department_id = ?", Integer.class, departmentId);
            if (deptCount == null || deptCount == 0) return result("error", "Department not found");
            Integer count = db.queryForObject("SELECT COUNT(*) FROM courses WHERE course_name = ? AND department_id = ?", Integer.class, name, departmentId);
            if (count != null && count > 0) return result("error", "Course already exists in this department");
            db.update("INSERT INTO courses (course_name, department_id) VALUES (?, ?)", name, departmentId);
            return result("success", "Course added successfully");
        } catch (Exception e) {
            return result("error", "Course creation failed: " + e.getMessage());
        }
    }

    @DeleteMapping("/courses/{id}")
    public Map<String, Object> deleteCourse(@PathVariable int id) {
        try {
            int affected = db.update("DELETE FROM courses WHERE course_id = ?", id);
            return affected == 0 ? result("error", "Course not found") : result("success", "Course deleted successfully");
        } catch (Exception e) {
            return result("error", "Course deletion failed: " + e.getMessage());
        }
    }

    private String value(Map<String, Object> body, String key) {
        Object v = body.get(key);
        return v == null ? "" : String.valueOf(v).trim();
    }

    private Map<String, Object> result(String status, String message) {
        Map<String, Object> response = new HashMap<>();
        response.put("status", status);
        response.put("message", message);
        return response;
    }
}
