mvn -f pom.xml package
mvn package
java -jar target/openai-cli-1.0.0-SNAPSHOT.jar --mode text --model gpt-4o --prompt "Explain Knowledge Graph"
