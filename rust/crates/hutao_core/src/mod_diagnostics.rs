use serde::{Deserialize, Serialize};
use std::collections::{HashMap, HashSet};

#[derive(Debug, Clone, Deserialize)]
pub struct ModDiagnosticsInput {
    #[serde(default)]
    pub minecraft_version: String,
    #[serde(default)]
    pub mod_loader: String,
    #[serde(default)]
    pub mods: Vec<InstalledModDescriptor>,
}

#[derive(Debug, Clone, Deserialize)]
pub struct InstalledModDescriptor {
    #[serde(default)]
    pub file_name: String,
    #[serde(default)]
    pub mod_id: String,
    #[serde(default)]
    pub name: String,
    #[serde(default)]
    pub version: String,
    #[serde(default)]
    pub enabled: bool,
    #[serde(default)]
    pub loader: String,
    #[serde(default)]
    pub depends: Vec<ModConstraint>,
    #[serde(default)]
    pub conflicts: Vec<ModConstraint>,
    #[serde(default)]
    pub provides: Vec<String>,
}

#[derive(Debug, Clone, Deserialize)]
pub struct ModConstraint {
    #[serde(default)]
    pub mod_id: String,
    #[serde(default)]
    pub version_range: String,
    #[serde(default = "default_true")]
    pub mandatory: bool,
}

fn default_true() -> bool {
    true
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum IssueSeverity {
    Error,
    Warning,
    Info,
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum IssueKind {
    MissingDependency,
    DisabledDependency,
    DuplicateMod,
    ModConflict,
    LoaderMismatch,
    ObsoletePerformanceMod,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ModDiagnosticIssue {
    pub kind: IssueKind,
    pub severity: IssueSeverity,
    pub source_mod_id: String,
    pub source_mod_name: String,
    pub source_file_name: String,
    pub target_mod_id: String,
    pub target_file_name: String,
    pub required_version: String,
    pub suggested_modrinth_slug: String,
    pub suggested_query: String,
    pub detail_code: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ModDiagnosticsReport {
    pub total_mods: usize,
    pub enabled_mods: usize,
    pub error_count: usize,
    pub warning_count: usize,
    pub issues: Vec<ModDiagnosticIssue>,
    pub engine: String,
}

fn norm(id: &str) -> String {
    id.trim().to_ascii_lowercase()
}

fn is_virtual_dependency(id: &str) -> bool {
    matches!(
        id,
        "" | "minecraft"
            | "java"
            | "fabricloader"
            | "fabric-loader"
            | "quilt_loader"
            | "quilt-loader"
            | "forge"
            | "neoforge"
            | "fml"
            | "lowcodefml"
            | "javafml"
            | "mixinextras"
            | "com_llamalad7_mixinextras"
            | "jankson"
    )
}

fn canonical_dependency_alias(dep_id: &str, loader: &str) -> (String, String, String) {
    let lower = norm(dep_id);
    if lower == "fabric" || lower == "fabric-api" || lower.starts_with("fabric-") && lower != "fabric-language-kotlin" {
        return (
            "fabric-api".to_string(),
            "fabric-api".to_string(),
            "Fabric API".to_string(),
        );
    }
    if lower == "quilted_fabric_api" || lower == "qsl" || lower.starts_with("qsl_") {
        return (
            "qsl".to_string(),
            "qsl".to_string(),
            "Quilted Fabric API (QSL)".to_string(),
        );
    }
    match lower.as_str() {
        "fabric-language-kotlin" => (
            lower,
            "fabric-language-kotlin".to_string(),
            "Fabric Language Kotlin".to_string(),
        ),
        "kotlinforforge" | "thedarkcolour.kotlinforforge" => (
            "kotlinforforge".to_string(),
            "kotlin-for-forge".to_string(),
            "Kotlin for Forge".to_string(),
        ),
        "cloth-config" | "cloth-config2" | "cloth_config" => (
            "cloth-config".to_string(),
            "cloth-config".to_string(),
            "Cloth Config API".to_string(),
        ),
        "architectury" | "architectury-api" => (
            "architectury".to_string(),
            "architectury-api".to_string(),
            "Architectury API".to_string(),
        ),
        "yet_another_config_lib_v3" | "yet-another-config-lib" | "yacl" => (
            "yacl".to_string(),
            "yacl".to_string(),
            "YetAnotherConfigLib".to_string(),
        ),
        "owo" | "owo-lib" => (
            "owo-lib".to_string(),
            "owo-lib".to_string(),
            "oωo (owo-lib)".to_string(),
        ),
        "geckolib" | "geckolib3" => (
            "geckolib".to_string(),
            "geckolib".to_string(),
            "GeckoLib".to_string(),
        ),
        "curios" => ("curios".to_string(), "curios".to_string(), "Curios API".to_string()),
        "trinkets" => ("trinkets".to_string(), "trinkets".to_string(), "Trinkets".to_string()),
        "collective" => ("collective".to_string(), "collective".to_string(), "Collective".to_string()),
        "balm" => ("balm".to_string(), "balm".to_string(), "Balm".to_string()),
        "puzzleslib" => ("puzzleslib".to_string(), "puzzles-lib".to_string(), "Puzzles Lib".to_string()),
        "iceberg" => ("iceberg".to_string(), "iceberg".to_string(), "Iceberg".to_string()),
        "moonlight" => ("moonlight".to_string(), "moonlight".to_string(), "Moonlight Lib".to_string()),
        "supermartijn642configlib" => (
            "supermartijn642configlib".to_string(),
            "supermartijn642s-config-lib".to_string(),
            "SuperMartijn642's Config Lib".to_string(),
        ),
        "supermartijn642corelib" => (
            "supermartijn642corelib".to_string(),
            "supermartijn642s-core-lib".to_string(),
            "SuperMartijn642's Core Lib".to_string(),
        ),
        "ferritecore" | "ferrite-core" => (
            "ferritecore".to_string(),
            "ferrite-core".to_string(),
            "FerriteCore".to_string(),
        ),
        "sodium" | "sodium-extra" if lower == "sodium" => (
            "sodium".to_string(),
            if loader.contains("forge") && !loader.contains("neo") {
                "embeddium".to_string()
            } else {
                "sodium".to_string()
            },
            if loader.contains("forge") && !loader.contains("neo") {
                "Embeddium".to_string()
            } else {
                "Sodium".to_string()
            },
        ),
        "embeddium" => ("embeddium".to_string(), "embeddium".to_string(), "Embeddium".to_string()),
        "iris" => ("iris".to_string(), "iris".to_string(), "Iris Shaders".to_string()),
        "oculus" => ("oculus".to_string(), "oculus".to_string(), "Oculus".to_string()),
        "indium" => ("indium".to_string(), "indium".to_string(), "Indium".to_string()),
        "malilib" => ("malilib".to_string(), "malilib".to_string(), "MaLiLib".to_string()),
        "cicada" => ("cicada".to_string(), "cicada".to_string(), "CICADA".to_string()),
        "fzzy_config" => ("fzzy_config".to_string(), "fzzy-config".to_string(), "Fzzy Config".to_string()),
        _ => (lower.clone(), lower.clone(), dep_id.to_string()),
    }
}

fn parse_mc_minor(mc_version: &str) -> Option<(u32, u32)> {
    let clean = mc_version.trim();
    let mut parts = clean.split('.');
    let major = parts.next()?.parse::<u32>().ok()?;
    let minor = parts
        .next()
        .and_then(|s| s.split(|c: char| !c.is_ascii_digit()).next())
        .and_then(|s| s.parse::<u32>().ok())
        .unwrap_or(0);
    if major != 1 {
        return Some((major, minor));
    }
    Some((minor, parts.next().and_then(|s| s.split(|c: char| !c.is_ascii_digit()).next()).and_then(|s| s.parse::<u32>().ok()).unwrap_or(0)))
}

pub fn analyze_mod_diagnostics(input_json: &str) -> Result<String, String> {
    let input: ModDiagnosticsInput =
        serde_json::from_str(input_json).map_err(|e| format!("Invalid mod diagnostics JSON: {}", e))?;

    let target_loader = norm(&input.mod_loader);
    let enabled_mods: Vec<&InstalledModDescriptor> = input.mods.iter().filter(|m| m.enabled).collect();
    let disabled_mods: Vec<&InstalledModDescriptor> = input.mods.iter().filter(|m| !m.enabled).collect();

    let mut enabled_by_id: HashMap<String, Vec<&InstalledModDescriptor>> = HashMap::new();
    let mut disabled_by_id: HashMap<String, Vec<&InstalledModDescriptor>> = HashMap::new();

    for m in &enabled_mods {
        let mid = norm(&m.mod_id);
        if !mid.is_empty() {
            enabled_by_id.entry(mid).or_default().push(m);
        }
        for p in &m.provides {
            let pid = norm(p);
            if !pid.is_empty() {
                enabled_by_id.entry(pid).or_default().push(m);
            }
        }
    }
    for m in &disabled_mods {
        let mid = norm(&m.mod_id);
        if !mid.is_empty() {
            disabled_by_id.entry(mid).or_default().push(m);
        }
        for p in &m.provides {
            let pid = norm(p);
            if !pid.is_empty() {
                disabled_by_id.entry(pid).or_default().push(m);
            }
        }
    }

    let has_fabric_api = enabled_by_id.contains_key("fabric-api")
        || enabled_by_id.contains_key("fabric")
        || enabled_by_id.contains_key("quilted_fabric_api")
        || enabled_by_id.contains_key("qsl");
    let has_sinytra_connector = enabled_by_id.contains_key("connector")
        || enabled_by_id.contains_key("connectormod")
        || enabled_by_id.contains_key("sinytra_connector");

    let mut issues: Vec<ModDiagnosticIssue> = Vec::new();
    let mut seen_keys: HashSet<String> = HashSet::new();

    // 1. Duplicate enabled mods sharing identical primary mod_id
    let mut primary_counts: HashMap<String, Vec<&InstalledModDescriptor>> = HashMap::new();
    for m in &enabled_mods {
        let mid = norm(&m.mod_id);
        if !mid.is_empty() && mid != "unknown" {
            primary_counts.entry(mid).or_default().push(m);
        }
    }
    for (mid, list) in &primary_counts {
        if list.len() > 1 {
            let a = list[0];
            let b = list[1];
            let dedup_key = format!("DUP|{}", mid);
            if seen_keys.insert(dedup_key) {
                issues.push(ModDiagnosticIssue {
                    kind: IssueKind::DuplicateMod,
                    severity: IssueSeverity::Error,
                    source_mod_id: mid.clone(),
                    source_mod_name: a.name.clone(),
                    source_file_name: a.file_name.clone(),
                    target_mod_id: mid.clone(),
                    target_file_name: b.file_name.clone(),
                    required_version: a.version.clone(),
                    suggested_modrinth_slug: String::new(),
                    suggested_query: String::new(),
                    detail_code: "DUPLICATE_MOD_JAR".to_string(),
                });
            }
        }
    }

    // 2. Loader compatibility check
    if !target_loader.is_empty() && target_loader != "unknown" {
        for m in &enabled_mods {
            let mod_loader = norm(&m.loader);
            if mod_loader.is_empty() || mod_loader == "unknown" {
                continue;
            }
            let compatible = match target_loader.as_str() {
                "fabric" => mod_loader == "fabric",
                "quilt" => mod_loader == "quilt" || mod_loader == "fabric",
                "forge" => mod_loader == "forge",
                "neoforge" => {
                    mod_loader == "neoforge"
                        || mod_loader == "forge"
                        || (has_sinytra_connector && mod_loader == "fabric")
                }
                _ => true,
            };
            if !compatible {
                let dedup_key = format!("LOADER|{}", m.file_name);
                if seen_keys.insert(dedup_key) {
                    issues.push(ModDiagnosticIssue {
                        kind: IssueKind::LoaderMismatch,
                        severity: IssueSeverity::Error,
                        source_mod_id: norm(&m.mod_id),
                        source_mod_name: m.name.clone(),
                        source_file_name: m.file_name.clone(),
                        target_mod_id: target_loader.clone(),
                        target_file_name: m.file_name.clone(),
                        required_version: mod_loader,
                        suggested_modrinth_slug: String::new(),
                        suggested_query: String::new(),
                        detail_code: "WRONG_MOD_LOADER".to_string(),
                    });
                }
            }
        }
    }

    // 3. Missing / disabled required dependencies
    for m in &enabled_mods {
        for dep in &m.depends {
            if !dep.mandatory {
                continue;
            }
            let dep_raw = norm(&dep.mod_id);
            if is_virtual_dependency(&dep_raw) {
                continue;
            }
            let (canonical_id, modrinth_slug, query) = canonical_dependency_alias(&dep_raw, &target_loader);
            if canonical_id == "fabric-api" && has_fabric_api {
                continue;
            }
            if canonical_id == "qsl" && (enabled_by_id.contains_key("qsl") || enabled_by_id.contains_key("quilted_fabric_api")) {
                continue;
            }

            let is_present_enabled = enabled_by_id.contains_key(&dep_raw)
                || enabled_by_id.contains_key(&canonical_id)
                || (canonical_id == "embeddium" && enabled_by_id.contains_key("sodium"))
                || (canonical_id == "sodium" && enabled_by_id.contains_key("embeddium"));

            if is_present_enabled {
                continue;
            }

            // Check if the dependency exists on disk but is currently disabled
            let disabled_match = disabled_by_id
                .get(&dep_raw)
                .or_else(|| disabled_by_id.get(&canonical_id))
                .and_then(|v| v.first().copied());

            if let Some(disabled_mod) = disabled_match {
                let dedup_key = format!("DIS|{}|{}", m.mod_id, canonical_id);
                if seen_keys.insert(dedup_key) {
                    issues.push(ModDiagnosticIssue {
                        kind: IssueKind::DisabledDependency,
                        severity: IssueSeverity::Error,
                        source_mod_id: norm(&m.mod_id),
                        source_mod_name: m.name.clone(),
                        source_file_name: m.file_name.clone(),
                        target_mod_id: canonical_id,
                        target_file_name: disabled_mod.file_name.clone(),
                        required_version: dep.version_range.clone(),
                        suggested_modrinth_slug: String::new(),
                        suggested_query: String::new(),
                        detail_code: "DEPENDENCY_DISABLED".to_string(),
                    });
                }
            } else {
                let dedup_key = format!("MISS|{}|{}", norm(&m.mod_id), canonical_id);
                if seen_keys.insert(dedup_key) {
                    issues.push(ModDiagnosticIssue {
                        kind: IssueKind::MissingDependency,
                        severity: IssueSeverity::Error,
                        source_mod_id: norm(&m.mod_id),
                        source_mod_name: m.name.clone(),
                        source_file_name: m.file_name.clone(),
                        target_mod_id: canonical_id,
                        target_file_name: String::new(),
                        required_version: dep.version_range.clone(),
                        suggested_modrinth_slug: modrinth_slug,
                        suggested_query: query,
                        detail_code: "MISSING_REQUIRED_DEPENDENCY".to_string(),
                    });
                }
            }
        }
    }

    // 4. Declared mod conflicts / breaks
    for m in &enabled_mods {
        let src_id = norm(&m.mod_id);
        for conflict in &m.conflicts {
            let cid = norm(&conflict.mod_id);
            if cid.is_empty() || cid == src_id {
                continue;
            }
            if let Some(targets) = enabled_by_id.get(&cid) {
                if let Some(target_mod) = targets.first() {
                    let (a, b): (&InstalledModDescriptor, &InstalledModDescriptor) = if src_id <= cid {
                        (*m, *target_mod)
                    } else {
                        (*target_mod, *m)
                    };
                    let dedup_key = format!("CONF|{}|{}", norm(&a.mod_id), norm(&b.mod_id));
                    if seen_keys.insert(dedup_key) {
                        issues.push(ModDiagnosticIssue {
                            kind: IssueKind::ModConflict,
                            severity: IssueSeverity::Error,
                            source_mod_id: norm(&a.mod_id),
                            source_mod_name: a.name.clone(),
                            source_file_name: a.file_name.clone(),
                            target_mod_id: norm(&b.mod_id),
                            target_file_name: b.file_name.clone(),
                            required_version: conflict.version_range.clone(),
                            suggested_modrinth_slug: String::new(),
                            suggested_query: b.name.clone(),
                            detail_code: "DECLARED_INCOMPATIBILITY".to_string(),
                        });
                    }
                }
            }
        }
    }

    // 5. Curated performance & renderer conflict matrix
    let curated_conflicts: &[(&str, &str, &str)] = &[
        ("optifine", "sodium", "OPTIFINE_SODIUM_CONFLICT"),
        ("optifabric", "sodium", "OPTIFINE_SODIUM_CONFLICT"),
        ("optifine", "embeddium", "OPTIFINE_EMBEDDIUM_CONFLICT"),
        ("optifine", "rubidium", "OPTIFINE_RUBIDIUM_CONFLICT"),
        ("optifine", "iris", "OPTIFINE_IRIS_CONFLICT"),
        ("optifine", "oculus", "OPTIFINE_OCULUS_CONFLICT"),
        ("optifine", "immediatelyfast", "OPTIFINE_IMMEDIATELYFAST_CONFLICT"),
        ("optifabric", "iris", "OPTIFINE_IRIS_CONFLICT"),
        ("sodium", "embeddium", "DUPLICATE_RENDERER_CONFLICT"),
        ("sodium", "rubidium", "DUPLICATE_RENDERER_CONFLICT"),
        ("embeddium", "rubidium", "DUPLICATE_RENDERER_CONFLICT"),
        ("iris", "oculus", "DUPLICATE_SHADER_LOADER_CONFLICT"),
        ("lithium", "radium", "DUPLICATE_TICK_ENGINE_CONFLICT"),
        ("lithium", "canary", "DUPLICATE_TICK_ENGINE_CONFLICT"),
        ("radium", "canary", "DUPLICATE_TICK_ENGINE_CONFLICT"),
        ("starlight", "phosphor", "DUPLICATE_LIGHTING_ENGINE_CONFLICT"),
        ("starlight", "scalablelux", "DUPLICATE_LIGHTING_ENGINE_CONFLICT"),
        ("phosphor", "scalablelux", "DUPLICATE_LIGHTING_ENGINE_CONFLICT"),
    ];

    for &(id_a, id_b, code) in curated_conflicts {
        if let (Some(mods_a), Some(mods_b)) = (enabled_by_id.get(id_a), enabled_by_id.get(id_b)) {
            if let (Some(ma), Some(mb)) = (mods_a.first(), mods_b.first()) {
                let dedup_key = format!("CONF|{}|{}", id_a.min(id_b), id_a.max(id_b));
                if seen_keys.insert(dedup_key) {
                    issues.push(ModDiagnosticIssue {
                        kind: IssueKind::ModConflict,
                        severity: IssueSeverity::Error,
                        source_mod_id: id_a.to_string(),
                        source_mod_name: ma.name.clone(),
                        source_file_name: ma.file_name.clone(),
                        target_mod_id: id_b.to_string(),
                        target_file_name: mb.file_name.clone(),
                        required_version: String::new(),
                        suggested_modrinth_slug: String::new(),
                        suggested_query: mb.name.clone(),
                        detail_code: code.to_string(),
                    });
                }
            }
        }
    }

    // 6. Obsolete / risky lighting mods on MC >= 1.20 / 1.20.5+
    if let Some((minor, patch)) = parse_mc_minor(&input.minecraft_version) {
        if minor > 20 || (minor == 20 && patch >= 5) {
            for outdated in ["starlight", "phosphor"] {
                if let Some(mods) = enabled_by_id.get(outdated) {
                    if let Some(m) = mods.first() {
                        let dedup_key = format!("OBS|{}", outdated);
                        if seen_keys.insert(dedup_key) {
                            issues.push(ModDiagnosticIssue {
                                kind: IssueKind::ObsoletePerformanceMod,
                                severity: IssueSeverity::Warning,
                                source_mod_id: outdated.to_string(),
                                source_mod_name: m.name.clone(),
                                source_file_name: m.file_name.clone(),
                                target_mod_id: "scalablelux".to_string(),
                                target_file_name: String::new(),
                                required_version: input.minecraft_version.clone(),
                                suggested_modrinth_slug: "scalablelux".to_string(),
                                suggested_query: "ScalableLux".to_string(),
                                detail_code: "OBSOLETE_LIGHTING_MOD_1_20_5_PLUS".to_string(),
                            });
                        }
                    }
                }
            }
        } else if minor == 20 {
            if let Some(mods) = enabled_by_id.get("phosphor") {
                if let Some(m) = mods.first() {
                    let dedup_key = "OBS|phosphor".to_string();
                    if seen_keys.insert(dedup_key) {
                        issues.push(ModDiagnosticIssue {
                            kind: IssueKind::ObsoletePerformanceMod,
                            severity: IssueSeverity::Warning,
                            source_mod_id: "phosphor".to_string(),
                            source_mod_name: m.name.clone(),
                            source_file_name: m.file_name.clone(),
                            target_mod_id: String::new(),
                            target_file_name: String::new(),
                            required_version: input.minecraft_version.clone(),
                            suggested_modrinth_slug: String::new(),
                            suggested_query: String::new(),
                            detail_code: "PHOSPHOR_REDUNDANT_1_20".to_string(),
                        });
                    }
                }
            }
        }
    }

    let error_count = issues
        .iter()
        .filter(|i| i.severity == IssueSeverity::Error)
        .count();
    let warning_count = issues
        .iter()
        .filter(|i| i.severity == IssueSeverity::Warning)
        .count();

    let report = ModDiagnosticsReport {
        total_mods: input.mods.len(),
        enabled_mods: enabled_mods.len(),
        error_count,
        warning_count,
        issues,
        engine: "hutao_core::mod_diagnostics (Rust)".to_string(),
    };

    serde_json::to_string(&report).map_err(|e| e.to_string())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn detects_missing_fabric_api_and_conflicts() {
        let json = r#"{
            "minecraft_version": "1.20.1",
            "mod_loader": "fabric",
            "mods": [
                {
                    "file_name": "sodium-fabric-mc1.20.1-0.5.8.jar",
                    "mod_id": "sodium",
                    "name": "Sodium",
                    "version": "0.5.8",
                    "enabled": true,
                    "loader": "fabric",
                    "depends": [
                        {"mod_id": "fabric-api-base", "version_range": "*", "mandatory": true}
                    ],
                    "conflicts": [],
                    "provides": []
                },
                {
                    "file_name": "optifabric-1.14.3.jar",
                    "mod_id": "optifabric",
                    "name": "OptiFabric",
                    "version": "1.14.3",
                    "enabled": true,
                    "loader": "fabric",
                    "depends": [],
                    "conflicts": [],
                    "provides": []
                }
            ]
        }"#;
        let out = analyze_mod_diagnostics(json).unwrap();
        let report: ModDiagnosticsReport = serde_json::from_str(&out).unwrap();
        assert!(report
            .issues
            .iter()
            .any(|i| i.kind == IssueKind::MissingDependency && i.suggested_modrinth_slug == "fabric-api"));
        assert!(report
            .issues
            .iter()
            .any(|i| i.kind == IssueKind::ModConflict && i.detail_code == "OPTIFINE_SODIUM_CONFLICT"));
    }

    #[test]
    fn recognizes_disabled_dependency_and_loader_mismatch() {
        let json = r#"{
            "minecraft_version": "1.21.1",
            "mod_loader": "neoforge",
            "mods": [
                {
                    "file_name": "entityculling-neoforge-1.7.0.jar",
                    "mod_id": "entityculling",
                    "name": "EntityCulling",
                    "version": "1.7.0",
                    "enabled": true,
                    "loader": "neoforge",
                    "depends": [{"mod_id": "cloth-config", "version_range": ">=15.0", "mandatory": true}],
                    "conflicts": [],
                    "provides": []
                },
                {
                    "file_name": "cloth-config-15.0.140-neoforge.jar.disabled",
                    "mod_id": "cloth-config",
                    "name": "Cloth Config",
                    "version": "15.0.140",
                    "enabled": false,
                    "loader": "neoforge",
                    "depends": [],
                    "conflicts": [],
                    "provides": []
                },
                {
                    "file_name": "iris-fabric-1.8.0.jar",
                    "mod_id": "iris",
                    "name": "Iris",
                    "version": "1.8.0",
                    "enabled": true,
                    "loader": "fabric",
                    "depends": [],
                    "conflicts": [],
                    "provides": []
                }
            ]
        }"#;
        let out = analyze_mod_diagnostics(json).unwrap();
        let report: ModDiagnosticsReport = serde_json::from_str(&out).unwrap();
        assert!(report
            .issues
            .iter()
            .any(|i| i.kind == IssueKind::DisabledDependency && i.target_mod_id == "cloth-config"));
        assert!(report
            .issues
            .iter()
            .any(|i| i.kind == IssueKind::LoaderMismatch && i.source_mod_id == "iris"));
    }

    #[test]
    fn detects_starlight_obsolete_on_1_20_6() {
        let json = r#"{
            "minecraft_version": "1.20.6",
            "mod_loader": "fabric",
            "mods": [
                {
                    "file_name": "starlight-1.1.3.jar",
                    "mod_id": "starlight",
                    "name": "Starlight",
                    "version": "1.1.3",
                    "enabled": true,
                    "loader": "fabric",
                    "depends": [],
                    "conflicts": [],
                    "provides": []
                }
            ]
        }"#;
        let out = analyze_mod_diagnostics(json).unwrap();
        let report: ModDiagnosticsReport = serde_json::from_str(&out).unwrap();
        assert!(report
            .issues
            .iter()
            .any(|i| i.kind == IssueKind::ObsoletePerformanceMod && i.suggested_modrinth_slug == "scalablelux"));
    }
}
