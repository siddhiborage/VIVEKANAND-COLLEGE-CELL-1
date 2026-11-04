package com.example.demo.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "*")
public class PlacementRoundController {

    @Autowired
    private JdbcTemplate db;


    // GET ROUNDS FOR A DRIVE
    @GetMapping("/placement-rounds/drive/{driveId}")
    public List<Map<String, Object>> getRoundsByDrive(
            @PathVariable int driveId) {

        return db.queryForList(
                """
                SELECT
                    r.round_id,
                    r.round_name,
                    r.application_id,
                    r.drive_id
                FROM placement_rounds r
                WHERE r.drive_id = ?
                ORDER BY r.round_id ASC
                """,
                driveId
        );
    }


    // GET ROUNDS FOR AN APPLICATION
    @GetMapping("/placement-rounds/application/{applicationId}")
    public List<Map<String, Object>> getRoundsByApplication(
            @PathVariable int applicationId) {

        return db.queryForList(
                """
                SELECT
                    r.round_id,
                    r.round_name,
                    r.application_id,
                    r.drive_id
                FROM placement_rounds r
                WHERE r.application_id = ?
                ORDER BY r.round_id ASC
                """,
                applicationId
        );
    }


    // GET ALL PLACEMENT ROUNDS
    @GetMapping("/placement-rounds")
    public List<Map<String, Object>> getAllRounds() {

        return db.queryForList(
                """
                SELECT
                    r.round_id,
                    r.round_name,
                    r.application_id,
                    r.drive_id,
                    d.jobTitle
                FROM placement_rounds r
                INNER JOIN placement_drives d
                    ON r.drive_id = d.drive_id
                ORDER BY r.round_id DESC
                """
        );
    }


    // CREATE PLACEMENT ROUND
    @PostMapping("/placement-rounds")
    public Map<String, Object> createRound(
            @RequestBody Map<String, Object> body) {

        try {

            int applicationId =
                    Integer.parseInt(
                            String.valueOf(
                                    body.get("application_id")
                            )
                    );

            int driveId =
                    Integer.parseInt(
                            String.valueOf(
                                    body.get("drive_id")
                            )
                    );

            String roundName =
                    String.valueOf(
                            body.get("round_name")
                    );


            // Check application
            Integer applicationExists =
                    db.queryForObject(
                            """
                            SELECT COUNT(*)
                            FROM job_applications
                            WHERE application_id = ?
                              AND drive_id = ?
                            """,
                            Integer.class,
                            applicationId,
                            driveId
                    );

            if (applicationExists == null ||
                applicationExists == 0) {

                return error(
                        "Invalid application or placement drive"
                );
            }


            // Insert round
            db.update(
                    """
                    INSERT INTO placement_rounds
                    (
                        round_name,
                        application_id,
                        drive_id
                    )
                    VALUES (?, ?, ?)
                    """,
                    roundName,
                    applicationId,
                    driveId
            );


            return success(
                    "Placement round created successfully"
            );

        } catch (Exception e) {

            return error(
                    "Failed to create placement round: "
                    + e.getMessage()
            );
        }
    }


    // UPDATE PLACEMENT ROUND
    @PutMapping("/placement-rounds/{roundId}")
    public Map<String, Object> updateRound(
            @PathVariable int roundId,
            @RequestBody Map<String, Object> body) {

        try {

            String roundName =
                    String.valueOf(
                            body.get("round_name")
                    );

            int affected =
                    db.update(
                            """
                            UPDATE placement_rounds
                            SET round_name = ?
                            WHERE round_id = ?
                            """,
                            roundName,
                            roundId
                    );

            if (affected == 0) {

                return error(
                        "Placement round not found"
                );
            }


            return success(
                    "Placement round updated successfully"
            );

        } catch (Exception e) {

            return error(
                    "Failed to update placement round: "
                    + e.getMessage()
            );
        }
    }


    // DELETE PLACEMENT ROUND
    @DeleteMapping("/placement-rounds/{roundId}")
    public Map<String, Object> deleteRound(
            @PathVariable int roundId) {

        try {

            int affected =
                    db.update(
                            """
                            DELETE FROM placement_rounds
                            WHERE round_id = ?
                            """,
                            roundId
                    );

            if (affected == 0) {

                return error(
                        "Placement round not found"
                );
            }


            return success(
                    "Placement round deleted successfully"
            );

        } catch (Exception e) {

            return error(
                    "Failed to delete placement round: "
                    + e.getMessage()
            );
        }
    }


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

        response.put(
                "error",
                message
        );

        return response;
    }
}