-- MySQL dump 10.13  Distrib 8.0.46, for Win64 (x86_64)
--
-- Host: localhost    Database: college_placement
-- ------------------------------------------------------
-- Server version	8.0.46

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;

--
-- Table structure for table `admins`
--

DROP TABLE IF EXISTS `admins`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `admins` (
  `id` int NOT NULL AUTO_INCREMENT,
  `admin_id` varchar(20) DEFAULT NULL,
  `fullName` varchar(100) NOT NULL,
  `email` varchar(100) NOT NULL,
  `username` varchar(100) NOT NULL,
  `passwordHash` varchar(255) NOT NULL,
  `createdAt` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `updatedAt` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `email` (`email`),
  UNIQUE KEY `username` (`username`),
  UNIQUE KEY `admin_id` (`admin_id`)
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `admins`
--

LOCK TABLES `admins` WRITE;
/*!40000 ALTER TABLE `admins` DISABLE KEYS */;
INSERT INTO `admins` VALUES (1,'ADM001','Vikas Patil','vikas.admin@gmail.com','vikas21','d50e8d4c6e4080392d7d21e917ee6e60b00ee276428bfd542662b95e55401bab','2026-08-26 15:36:35','2026-09-16 17:51:33'),(2,'ADM002','Test Admin','test-admin-20260909@example.com','testadmin20260909','7e6e0c3079a08c5cc6036789b57e951f65f82383913ba1a49ae992544f1b4b6e','2026-09-09 13:55:01','2026-09-16 17:51:33');
/*!40000 ALTER TABLE `admins` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `admins_backup`
--

DROP TABLE IF EXISTS `admins_backup`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `admins_backup` (
  `id` int NOT NULL DEFAULT '0',
  `admin_id` varchar(20) DEFAULT NULL,
  `fullName` varchar(100) NOT NULL,
  `email` varchar(100) NOT NULL,
  `username` varchar(100) NOT NULL,
  `passwordHash` varchar(255) NOT NULL,
  `createdAt` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `updatedAt` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `admins_backup`
--

LOCK TABLES `admins_backup` WRITE;
/*!40000 ALTER TABLE `admins_backup` DISABLE KEYS */;
INSERT INTO `admins_backup` VALUES (1,NULL,'Vikas Patil','vikas.admin@gmail.com','vikas21','d50e8d4c6e4080392d7d21e917ee6e60b00ee276428bfd542662b95e55401bab','2026-08-26 15:36:35','2026-09-14 17:05:35'),(2,NULL,'Test Admin','test-admin-20260909@example.com','testadmin20260909','7e6e0c3079a08c5cc6036789b57e951f65f82383913ba1a49ae992544f1b4b6e','2026-09-09 13:55:01','2026-09-09 13:55:01');
/*!40000 ALTER TABLE `admins_backup` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `companies`
--

DROP TABLE IF EXISTS `companies`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `companies` (
  `company_id` int NOT NULL AUTO_INCREMENT,
  `companyName` varchar(100) NOT NULL,
  `email` varchar(100) NOT NULL,
  `phone` varchar(15) NOT NULL,
  `website` varchar(255) NOT NULL,
  `type` varchar(100) NOT NULL,
  `industry` varchar(100) DEFAULT NULL,
  `location` varchar(150) NOT NULL,
  `username` varchar(50) DEFAULT NULL,
  `description` text,
  PRIMARY KEY (`company_id`),
  UNIQUE KEY `companyName` (`companyName`),
  UNIQUE KEY `email` (`email`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `companies`
--

LOCK TABLES `companies` WRITE;
/*!40000 ALTER TABLE `companies` DISABLE KEYS */;
INSERT INTO `companies` (`company_id`, `companyName`, `email`, `phone`, `website`, `type`, `location`, `username`, `description`)
VALUES (1,'TCS','tcs@gmail.com','9876543210','https://www.tcs.com','MNC','Mumbai','tcs_hr','');
/*!40000 ALTER TABLE `companies` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `companies_backup`
--

DROP TABLE IF EXISTS `companies_backup`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `companies_backup` (
  `id` int NOT NULL DEFAULT '0',
  `companyName` varchar(150) NOT NULL,
  `email` varchar(150) NOT NULL,
  `username` varchar(100) NOT NULL,
  `passwordHash` varchar(255) NOT NULL,
  `phone` varchar(20) DEFAULT NULL,
  `website` varchar(255) DEFAULT NULL,
  `industry` varchar(100) DEFAULT NULL,
  `location` varchar(255) DEFAULT NULL,
  `description` text,
  `createdAt` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `updatedAt` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `companies_backup`
--

LOCK TABLES `companies_backup` WRITE;
/*!40000 ALTER TABLE `companies_backup` DISABLE KEYS */;
INSERT INTO `companies_backup` VALUES (1,'TCS','tcs@test.com','tcs_admin','c54fe33273b4cea001ddeafab5251229cf029e9c575ca5d035339174ed90e0bd','9876543210','https://www.tcs.com','IT','Mumbai','Technology company','2026-08-27 17:42:38','2026-08-27 17:42:38'),(2,'Infosys','infosys@test.com','infosys_admin','8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92','9876543210','https://www.infosys.com','IT','Pune','IT Services Company','2026-08-29 07:42:39','2026-08-29 07:53:49'),(5,'KH.PVT','KH21@GMAIL.COM','kh04','1f8bcdfcd193490703d181fc3d6c77859d63b6632f31b1658ef56c42935a5da6','8486346096',NULL,'Automobile','New colony mumbai, Mumbai, Maharashtra','HR / Contact: V.K.Chowhan','2026-09-14 18:56:49','2026-09-14 18:56:49');
/*!40000 ALTER TABLE `companies_backup` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `hr`
--

DROP TABLE IF EXISTS `hr`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `hr` (
  `hr_id` int NOT NULL AUTO_INCREMENT,
  `company_id` int NOT NULL,
  `fullName` varchar(100) NOT NULL,
  `email` varchar(100) NOT NULL,
  `username` varchar(50) NOT NULL,
  `passwordHash` varchar(255) NOT NULL,
  PRIMARY KEY (`hr_id`),
  UNIQUE KEY `email` (`email`),
  UNIQUE KEY `username` (`username`),
  KEY `fk_hr_company` (`company_id`),
  CONSTRAINT `fk_hr_company` FOREIGN KEY (`company_id`) REFERENCES `companies` (`company_id`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `hr`
--

LOCK TABLES `hr` WRITE;
/*!40000 ALTER TABLE `hr` DISABLE KEYS */;
INSERT INTO `hr` VALUES (1,1,'TCS HR','tcs.hr@example.com','tcs_hr','18976886517c9983e095ec8c65d763a2584920c830e43df0f8e324c255a2267c');
/*!40000 ALTER TABLE `hr` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `password_reset_links`
--

DROP TABLE IF EXISTS `password_reset_links`;
CREATE TABLE `password_reset_links` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `email` varchar(255) NOT NULL,
  `role` varchar(20) NOT NULL,
  `token_hash` char(64) NOT NULL,
  `expires_at` datetime NOT NULL,
  `used` tinyint(1) NOT NULL DEFAULT '0',
  `attempts` tinyint unsigned NOT NULL DEFAULT '0',
  `created_at` datetime NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_password_reset_lookup` (`email`,`role`,`used`,`expires_at`),
  KEY `idx_password_reset_rate_limit` (`email`,`role`,`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

--
-- Table structure for table `job_applications`
--

DROP TABLE IF EXISTS `job_applications`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `job_applications` (
  `application_id` int NOT NULL AUTO_INCREMENT,
  `student_id` int NOT NULL,
  `drive_id` int NOT NULL,
  PRIMARY KEY (`application_id`),
  KEY `fk_application_student` (`student_id`),
  KEY `fk_application_drive` (`drive_id`),
  CONSTRAINT `fk_application_drive` FOREIGN KEY (`drive_id`) REFERENCES `placement_drives` (`drive_id`) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT `fk_application_student` FOREIGN KEY (`student_id`) REFERENCES `students` (`id`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `job_applications`
--

LOCK TABLES `job_applications` WRITE;
/*!40000 ALTER TABLE `job_applications` DISABLE KEYS */;
/*!40000 ALTER TABLE `job_applications` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `notifications`
--

DROP TABLE IF EXISTS `notifications`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `notifications` (
  `id` int NOT NULL AUTO_INCREMENT,
  `studentId` varchar(50) NOT NULL,
  `studentName` varchar(100) DEFAULT NULL,
  `email` varchar(100) DEFAULT NULL,
  `mobile` varchar(15) DEFAULT NULL,
  `title` varchar(200) NOT NULL,
  `message` text NOT NULL,
  `isRead` tinyint(1) NOT NULL DEFAULT '0',
  `sendEmail` tinyint(1) DEFAULT '0',
  `sendMobile` tinyint(1) DEFAULT '0',
  `emailStatus` varchar(30) DEFAULT 'pending',
  `mobileStatus` varchar(30) DEFAULT 'pending',
  `overallStatus` varchar(30) DEFAULT 'pending',
  `createdAt` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_studentId` (`studentId`),
  KEY `idx_createdAt` (`createdAt`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `notifications`
--

LOCK TABLES `notifications` WRITE;
/*!40000 ALTER TABLE `notifications` DISABLE KEYS */;
/*!40000 ALTER TABLE `notifications` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `offer_letters`
--

DROP TABLE IF EXISTS `offer_letters`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `offer_letters` (
  `student_id` int NOT NULL,
  `drive_id` int NOT NULL,
  `Offer_date` date NOT NULL,
  KEY `fk_offer_student` (`student_id`),
  KEY `fk_offer_drive` (`drive_id`),
  CONSTRAINT `fk_offer_drive` FOREIGN KEY (`drive_id`) REFERENCES `placement_drives` (`drive_id`) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT `fk_offer_student` FOREIGN KEY (`student_id`) REFERENCES `students` (`id`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `offer_letters`
--

LOCK TABLES `offer_letters` WRITE;
/*!40000 ALTER TABLE `offer_letters` DISABLE KEYS */;
/*!40000 ALTER TABLE `offer_letters` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `placement_drives`
--

DROP TABLE IF EXISTS `placement_drives`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `placement_drives` (
  `drive_id` int NOT NULL AUTO_INCREMENT,
  `company_id` int NOT NULL,
  `jobTitle` varchar(150) NOT NULL,
  `eligibility` varchar(255) NOT NULL,
  `jobType` varchar(50) NOT NULL,
  `drive_Date` date NOT NULL,
  `package_offered` decimal(10,2) NOT NULL,
  `application_deadline` date DEFAULT NULL,
  `minimum_cgpa` decimal(3,2) DEFAULT NULL,
  `location` varchar(255) DEFAULT NULL,
  `skills` text,
  `description` text,
  PRIMARY KEY (`drive_id`),
  KEY `fk_drive_company` (`company_id`),
  CONSTRAINT `fk_drive_company` FOREIGN KEY (`company_id`) REFERENCES `companies` (`company_id`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `placement_drives`
--

LOCK TABLES `placement_drives` WRITE;
/*!40000 ALTER TABLE `placement_drives` DISABLE KEYS */;
INSERT INTO `placement_drives` VALUES (1,1,'Data Analyst','BCA/BCS/BSc. CS','Full Time','2026-09-30',3.45,'2026-09-25',6.90,'Mumbai','Python, Power BI, SQL, Excel','.........');
/*!40000 ALTER TABLE `placement_drives` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `placement_drives_backup`
--

DROP TABLE IF EXISTS `placement_drives_backup`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `placement_drives_backup` (
  `id` int NOT NULL DEFAULT '0',
  `companyId` int NOT NULL,
  `jobTitle` varchar(150) NOT NULL,
  `jobDescription` text,
  `eligibility` varchar(255) DEFAULT NULL,
  `skills` varchar(500) DEFAULT NULL,
  `location` varchar(255) DEFAULT NULL,
  `jobType` varchar(100) DEFAULT NULL,
  `packageOffered` varchar(100) DEFAULT NULL,
  `driveDate` date DEFAULT NULL,
  `applicationDeadline` date DEFAULT NULL,
  `status` varchar(50) DEFAULT 'Open',
  `createdAt` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `updatedAt` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `placement_drives_backup`
--

LOCK TABLES `placement_drives_backup` WRITE;
/*!40000 ALTER TABLE `placement_drives_backup` DISABLE KEYS */;
INSERT INTO `placement_drives_backup` VALUES (1,1,'Software Developer','Language -English','BCS / BCA','Java / Python / C++','Remote','Full Time','3.2','2026-09-01','2026-09-10','Open','2026-08-29 08:39:16','2026-08-29 08:39:16'),(2,5,'Analyst','Key Responsibilities\n\nData Collection: Gather information from primary and secondary databases, spreadsheets, and tracking systems.\n\nData Cleaning: Review reports and raw data to fix code issues, remove duplicate info, and ensure data quality.\n\nProcess Improvement: Collaborate with cross-functional teams to recommend data-driven operational improvements and efficiencies.','BCA / BCS / BSC CS','Python, Power BI, SQL, Excel','Mumbai','Full Time','3.45','2026-09-25','2026-09-10','Open','2026-09-14 19:05:26','2026-09-14 19:06:17');
/*!40000 ALTER TABLE `placement_drives_backup` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `placement_rounds`
--

DROP TABLE IF EXISTS `placement_rounds`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `placement_rounds` (
  `round_id` int NOT NULL AUTO_INCREMENT,
  `round_name` varchar(100) NOT NULL,
  `application_id` int NOT NULL,
  `drive_id` int NOT NULL,
  PRIMARY KEY (`round_id`),
  KEY `fk_round_application` (`application_id`),
  KEY `fk_round_drive` (`drive_id`),
  CONSTRAINT `fk_round_application` FOREIGN KEY (`application_id`) REFERENCES `job_applications` (`application_id`) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT `fk_round_drive` FOREIGN KEY (`drive_id`) REFERENCES `placement_drives` (`drive_id`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `placement_rounds`
--

LOCK TABLES `placement_rounds` WRITE;
/*!40000 ALTER TABLE `placement_rounds` DISABLE KEYS */;
/*!40000 ALTER TABLE `placement_rounds` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `results`
--

DROP TABLE IF EXISTS `results`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `results` (
  `student_id` int NOT NULL,
  `drive_id` int NOT NULL,
  `round_id` int NOT NULL,
  `marks` int NOT NULL,
  KEY `fk_result_student` (`student_id`),
  KEY `fk_result_drive` (`drive_id`),
  KEY `fk_result_round` (`round_id`),
  CONSTRAINT `fk_result_drive` FOREIGN KEY (`drive_id`) REFERENCES `placement_drives` (`drive_id`) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT `fk_result_round` FOREIGN KEY (`round_id`) REFERENCES `placement_rounds` (`round_id`) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT `fk_result_student` FOREIGN KEY (`student_id`) REFERENCES `students` (`id`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `results`
--

LOCK TABLES `results` WRITE;
/*!40000 ALTER TABLE `results` DISABLE KEYS */;
/*!40000 ALTER TABLE `results` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `selections`
--

DROP TABLE IF EXISTS `selections`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `selections` (
  `application_id` int NOT NULL,
  `student_id` int NOT NULL,
  `company_id` int NOT NULL,
  `drive_id` int NOT NULL,
  UNIQUE KEY `application_id` (`application_id`),
  KEY `fk_selection_student` (`student_id`),
  KEY `fk_selection_company` (`company_id`),
  KEY `fk_selection_drive` (`drive_id`),
  CONSTRAINT `fk_selection_application` FOREIGN KEY (`application_id`) REFERENCES `job_applications` (`application_id`) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT `fk_selection_company` FOREIGN KEY (`company_id`) REFERENCES `companies` (`company_id`) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT `fk_selection_drive` FOREIGN KEY (`drive_id`) REFERENCES `placement_drives` (`drive_id`) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT `fk_selection_student` FOREIGN KEY (`student_id`) REFERENCES `students` (`id`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `selections`
--

LOCK TABLES `selections` WRITE;
/*!40000 ALTER TABLE `selections` DISABLE KEYS */;
/*!40000 ALTER TABLE `selections` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `student_profiles`
--

DROP TABLE IF EXISTS `student_profiles`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `student_profiles` (
  `student_id` int NOT NULL,
  `gender` varchar(10) NOT NULL,
  `dob` date NOT NULL,
  `address` varchar(255) NOT NULL,
  `city` varchar(100) NOT NULL,
  `state` varchar(100) NOT NULL,
  `academicyear` varchar(20) NOT NULL,
  `graduationyear` varchar(20) NOT NULL,
  `admissionyear` varchar(20) NOT NULL,
  `tenthpercentage` decimal(5,2) NOT NULL,
  `twelthpercentage` decimal(5,2) NOT NULL,
  `skills` text NOT NULL,
  `resumeUrl` varchar(255) NOT NULL,
  `profilePhoto` varchar(255) NOT NULL,
  `cgpa` decimal(4,2) NOT NULL,
  PRIMARY KEY (`student_id`),
  CONSTRAINT `fk_student_profile` FOREIGN KEY (`student_id`) REFERENCES `students` (`id`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `student_profiles`
--

LOCK TABLES `student_profiles` WRITE;
/*!40000 ALTER TABLE `student_profiles` DISABLE KEYS */;
INSERT INTO `student_profiles` VALUES (1,'Male','2003-05-15','Pune','Pune','Maharashtra','2025-2026','2026','2023',85.50,82.00,'Java, HTML, CSS, MySQL','','/uploads/profile-photos/0ef14273-db0b-42f9-852f-4bb479b2aa3c.jpg',8.50);
/*!40000 ALTER TABLE `student_profiles` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `students`
--

DROP TABLE IF EXISTS `students`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `students` (
  `id` int NOT NULL AUTO_INCREMENT,
  `student_id` varchar(20) DEFAULT NULL,
  `fullName` varchar(100) NOT NULL,
  `email` varchar(100) NOT NULL,
  `username` varchar(50) NOT NULL,
  `passwordHash` varchar(255) NOT NULL,
  `mobile` varchar(15) NOT NULL,
  `course` varchar(50) NOT NULL,
  `department` varchar(100) NOT NULL,
  `gender` varchar(20) DEFAULT NULL,
  `dob` date DEFAULT NULL,
  `address` varchar(255) DEFAULT NULL,
  `city` varchar(100) DEFAULT NULL,
  `state` varchar(100) DEFAULT NULL,
  `academicYear` varchar(20) DEFAULT NULL,
  `admissionYear` varchar(10) DEFAULT NULL,
  `graduationYear` varchar(10) DEFAULT NULL,
  `tenthPercentage` decimal(5,2) DEFAULT NULL,
  `twelfthPercentage` decimal(5,2) DEFAULT NULL,
  `cgpa` decimal(4,2) DEFAULT NULL,
  `skills` text,
  `resumeUrl` varchar(500) DEFAULT NULL,
  `profilePhoto` varchar(500) DEFAULT NULL,
  `placedCompany` varchar(150) DEFAULT NULL,
  `packageOffered` decimal(10,2) DEFAULT NULL,
  `createdAt` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `updatedAt` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `email` (`email`),
  UNIQUE KEY `username` (`username`),
  UNIQUE KEY `mobile` (`mobile`),
  UNIQUE KEY `student_id` (`student_id`)
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `students`
--

LOCK TABLES `students` WRITE;
/*!40000 ALTER TABLE `students` DISABLE KEYS */;
INSERT INTO `students` VALUES (1,'STU001','Test Student','teststudent@example.com','teststudent','8776f108e247ab1e2b323042c049c266407c81fbad41bde1e8dfc1bb66fd267e','9876543210','B.Sc Computer Science','Computer Science & Engineering',NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'2026-09-15 16:33:41','2026-09-16 17:51:08'),(2,'STU002','kartik shinde','kartiks08@gmail.com','kartik','5d497870815db721decd3c0a32c6d8770c68672d44428a4f474dde91251c8aa3','8421909409','MCA','Computer Science & Engineering',NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'2026-09-16 17:26:46','2026-09-16 17:51:08'),(3,'STU003','swapnil patil','swapnilpatil21sp@gmail.com','swapnil21','deb84ae36cfaf326cf15f8da1907abf081bc1790dc487e12f58bd9f25b57d8dd','8421917657','M.Tech','Computer Science & Engineering',NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,'2026-09-19 14:32:58','2026-09-19 14:32:58');
/*!40000 ALTER TABLE `students` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `students_backup`
--

DROP TABLE IF EXISTS `students_backup`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `students_backup` (
  `id` int NOT NULL DEFAULT '0',
  `studentId` varchar(50) NOT NULL,
  `fullName` varchar(100) NOT NULL,
  `email` varchar(100) NOT NULL,
  `username` varchar(100) NOT NULL,
  `passwordHash` varchar(255) DEFAULT NULL,
  `mobile` varchar(15) DEFAULT NULL,
  `gender` varchar(20) DEFAULT NULL,
  `dob` date DEFAULT NULL,
  `address` varchar(255) DEFAULT NULL,
  `city` varchar(100) DEFAULT NULL,
  `state` varchar(100) DEFAULT NULL,
  `course` varchar(100) DEFAULT NULL,
  `academicYear` varchar(20) DEFAULT NULL,
  `admissionYear` varchar(10) DEFAULT NULL,
  `graduationYear` varchar(10) DEFAULT NULL,
  `tenthPercentage` decimal(5,2) DEFAULT NULL,
  `twelfthPercentage` decimal(5,2) DEFAULT NULL,
  `department` varchar(100) DEFAULT NULL,
  `cgpa` decimal(4,2) DEFAULT NULL,
  `skills` text,
  `resumeUrl` varchar(500) DEFAULT NULL,
  `profilePhoto` varchar(500) DEFAULT NULL,
  `placementStatus` varchar(50) DEFAULT 'Not Placed',
  `placedCompany` varchar(150) DEFAULT NULL,
  `packageOffered` decimal(10,2) DEFAULT NULL,
  `createdAt` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `updatedAt` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `students_backup`
--

LOCK TABLES `students_backup` WRITE;
/*!40000 ALTER TABLE `students_backup` DISABLE KEYS */;
INSERT INTO `students_backup` VALUES (2,'STU002','Rahul Patil Updated','rahul@example.com','rahulpatil','85777f270ad7cf2a790981bbae3c4e484a1dc55e24a77390d692fbf1cffa12fa','9876543211','Male','2004-05-20','Pune','Pune','Maharashtra','BCA','2026','2023','2026',80.00,82.00,'Computer Science',8.50,'[\"JavaScript\",\"React\",\"Node.js\"]',NULL,NULL,'Not Placed',NULL,NULL,'2026-08-25 17:09:08','2026-08-25 17:12:40'),(3,'STU003','raj s patil','raj@gmail.com','raj_21','53862dfe088b7958128e56235652210ee76a58510b5375f46b471d31e7eccb70','8421917638',NULL,NULL,NULL,NULL,NULL,'B.Tech',NULL,NULL,NULL,NULL,NULL,'Computer Science & Engineering',NULL,NULL,NULL,NULL,'Not Placed',NULL,NULL,'2026-08-25 17:46:28','2026-08-25 17:46:28'),(4,'STU004','Rahul Patil','rahultest01@gmail.com','rahultest01','687f6da20de59091e67f594827cdee268125feb3aed1c3bad77d0f6761eb198a','9876543210',NULL,NULL,NULL,NULL,NULL,'B.E.',NULL,NULL,NULL,NULL,NULL,'Information Technology',NULL,NULL,NULL,NULL,'Not Placed',NULL,NULL,'2026-08-25 17:47:31','2026-08-25 17:47:31'),(5,'STU005','pratik patil','pratik@gmail.com','pratik_21','0de40cabe3e3b81b0f1377b55a696c1b4380fe3743168b882eb15ff6a1b275d3','9421917628',NULL,NULL,NULL,NULL,NULL,'B.E.',NULL,NULL,NULL,NULL,NULL,'Computer Science & Engineering',NULL,NULL,NULL,NULL,'Not Placed',NULL,NULL,'2026-08-26 05:39:18','2026-08-26 05:39:18'),(6,'STU006','pratik patil','pratik21@gmail.com','praik_21','0de40cabe3e3b81b0f1377b55a696c1b4380fe3743168b882eb15ff6a1b275d3','9421917628',NULL,NULL,NULL,NULL,NULL,'B.E.',NULL,NULL,NULL,NULL,NULL,'Computer Science & Engineering',NULL,NULL,NULL,NULL,'Not Placed',NULL,NULL,'2026-08-26 05:56:40','2026-08-26 05:56:40'),(7,'STU007','raj patil','raj04@gmail.com','raj04','9d7caa551cc03f0984a58f1d6fb5215b91cd50f8e6a31ecb71fcd807b14522c9','8421917654',NULL,NULL,NULL,NULL,NULL,'B.Tech',NULL,NULL,NULL,NULL,NULL,'Electrical Engineering',NULL,NULL,NULL,NULL,'Not Placed',NULL,NULL,'2026-08-27 17:03:34','2026-08-27 17:03:34'),(8,'STU008','raj','rajp04@gmail.com','rajp04','dc1e834c442a4b664194b7fc3bf340bd2a766d99b770fc1733383b65be7c172c','9746365436',NULL,NULL,NULL,NULL,NULL,'B.Sc',NULL,NULL,NULL,NULL,NULL,'Computer Science & Engineering',NULL,NULL,NULL,NULL,'Not Placed',NULL,NULL,'2026-08-29 08:24:51','2026-08-29 08:24:51'),(9,'STU009','Vikas Patil','vikaspatil@gmail.com','vikas04','63d4096dc488a8f296f51a9870b81b19ce6c70a0423f6f688b0c565e9d279b21','8421917659','Male','2004-10-21','navin vsahat chandgad','Kolhapur','Maharashtra','BCA','2026','2025','2027',83.00,81.00,'Computer Science & Engineering',9.45,'[\"java\",\"python\"]','/uploads/resumes/student_9_ee8ba953-c441-4685-9c39-736ffddd3a1a.docx','/uploads/profile-photos/student_9_f586ba41-91bb-4422-b779-7560ee6e0120.png','Not Placed',NULL,NULL,'2026-09-09 14:03:50','2026-09-10 19:00:30');
/*!40000 ALTER TABLE `students_backup` ENABLE KEYS */;
UNLOCK TABLES;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed on 2026-09-26 13:23:16
