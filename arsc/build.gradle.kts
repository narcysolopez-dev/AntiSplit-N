plugins { `java-library` }
java {
    sourceCompatibility = JavaVersion.VERSION_1_8
    targetCompatibility = JavaVersion.VERSION_1_8
}
sourceSets.main {
    java.setSrcDirs(listOf("../third_party/ARSCLib/src/main/java"))
    resources.setSrcDirs(listOf("../third_party/ARSCLib/src/main/resources"))
}
tasks.jar {
    exclude("android/**", "org/xmlpull/**", "com/reandroid/test/**")
    from("../third_party/ARSCLib/LICENSE") { into("META-INF") }
}
