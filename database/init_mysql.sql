-- Script d'initialisation de référence MySQL pour StageENSA
-- Base de données unique : stage_ensa

CREATE DATABASE IF NOT EXISTS stage_ensa
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE stage_ensa;

-- Les tables sont générées automatiquement par Hibernate (spring.jpa.hibernate.ddl-auto=update)
-- et les données de référence (6 filières, année 2026-2027, 4 salles, 15 paramètres RG46,
-- et les 6 coordinateurs par filière) sont initialisées par DataInitializer.java.
