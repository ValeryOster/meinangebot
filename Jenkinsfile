// Pipeline für meinangebot
//
//  1. Checkout + Build   – automatisch bei jedem Push nach master (Abfrage alle 5 Minuten)
//  2. Tests              – startet erst nach Klick auf "Prüfen"
//  3. Deploy             – startet erst nach Klick auf "Deployen":
//                          jar nach /var/www/http/angebot/ kopieren, angebot.service neu starten,
//                          bei Fehlstart automatisch die vorherige Version zurückspielen.
//
// Einrichtung des Servers: docs/JENKINS.md

pipeline {
    agent any

    tools {
        maven 'M3'
        jdk 'jdk17'
    }

    triggers {
        // fragt GitHub alle ~5 Minuten nach neuen Commits (alternativ: GitHub-Webhook, siehe docs/JENKINS.md)
        pollSCM('H/5 * * * *')
    }

    options {
        // ein neuer Push bricht einen alten Build ab, der noch auf "Prüfen"/"Deployen" wartet
        disableConcurrentBuilds(abortPrevious: true)
        buildDiscarder(logRotator(numToKeepStr: '15', artifactNumToKeepStr: '5'))
    }

    environment {
        DEPLOY_DIR = '/var/www/http/angebot'
        JAR_NAME   = 'angebotapp.jar'
        SERVICE    = 'angebot.service'
    }

    stages {
        stage('Checkout') {
            steps {
                checkout scm
                sh 'git log -1 --format="%h %an: %s"'
            }
        }

        stage('Build') {
            steps {
                // baut Angular (Node wird von Maven nach frontend/target geladen) und das Spring-Boot-jar;
                // "install" legt das Frontend-Modul ins lokale Maven-Repository für den Test-Schritt
                sh 'mvn -B clean install -DskipTests'
                archiveArtifacts artifacts: "backend/target/${JAR_NAME}", fingerprint: true
            }
        }

        stage('Tests') {
            input {
                message 'Tests starten?'
                ok 'Prüfen'
            }
            steps {
                sh 'mvn -B -pl backend test'
            }
            post {
                always {
                    junit allowEmptyResults: true, testResults: 'backend/target/surefire-reports/*.xml'
                }
            }
        }

        stage('Deploy') {
            input {
                message "Nach /var/www/http/angebot deployen und angebot.service neu starten?"
                ok 'Deployen'
            }
            steps {
                sh '''
                    set -eu
                    NEW_JAR="backend/target/${JAR_NAME}"
                    TARGET="${DEPLOY_DIR}/${JAR_NAME}"
                    BACKUP="${DEPLOY_DIR}/${JAR_NAME}.bak"

                    test -f "$NEW_JAR"
                    mkdir -p "$DEPLOY_DIR"

                    echo ">> Stoppe ${SERVICE}"
                    sudo -n systemctl stop "${SERVICE}" || true

                    if [ -f "$TARGET" ]; then
                        echo ">> Sichere alte Version nach $BACKUP"
                        cp -p "$TARGET" "$BACKUP"
                    fi

                    # erst unter temporärem Namen kopieren, dann umbenennen (kein halb kopiertes jar)
                    cp "$NEW_JAR" "$TARGET.tmp"
                    mv -f "$TARGET.tmp" "$TARGET"

                    echo ">> Starte ${SERVICE}"
                    sudo -n systemctl start "${SERVICE}"
                '''
                // Spring Boot braucht einige Sekunden; der Dienst muss danach noch laufen
                sh '''
                    set -u
                    for i in $(seq 1 12); do
                        sleep 5
                        if ! systemctl is-active --quiet "${SERVICE}"; then
                            echo ">> ${SERVICE} ist nicht aktiv"
                            exit 1
                        fi
                    done
                    echo ">> ${SERVICE} läuft seit 60 Sekunden stabil"
                '''
            }
            post {
                failure {
                    echo 'Deploy fehlgeschlagen – stelle die vorherige Version wieder her'
                    sh '''
                        TARGET="${DEPLOY_DIR}/${JAR_NAME}"
                        BACKUP="${DEPLOY_DIR}/${JAR_NAME}.bak"
                        journalctl -u "${SERVICE}" -n 60 --no-pager 2>/dev/null || true
                        if [ -f "$BACKUP" ]; then
                            sudo -n systemctl stop "${SERVICE}" || true
                            cp -p "$BACKUP" "$TARGET"
                            sudo -n systemctl start "${SERVICE}" || true
                            echo ">> Vorherige Version wieder gestartet"
                        fi
                    '''
                }
            }
        }
    }

    post {
        success {
            echo "Fertig: ${env.JOB_NAME} #${env.BUILD_NUMBER}"
        }
    }
}
