# To-Do List API (Spring Boot + GitLab CI/CD + AWS EC2)

API REST con un CRUD de **tareas por hacer**, pruebas unitarias y un pipeline de GitLab con 6 etapas
que despliega la aplicacion en una instancia EC2 de AWS por SSH.

## 1. La API

| Metodo | Ruta | Descripcion |
|--------|------|-------------|
| GET | `/api/tasks` | Lista todas las tareas (filtro opcional `?completed=true/false`) |
| GET | `/api/tasks/{id}` | Obtiene una tarea (404 si no existe) |
| POST | `/api/tasks` | Crea una tarea (201). `title` es obligatorio |
| PUT | `/api/tasks/{id}` | Actualiza una tarea |
| DELETE | `/api/tasks/{id}` | Elimina una tarea (204) |
| GET | `/health` | Devuelve `{"status":"UP"}` (usado por la etapa `verify`) |

Ejemplo de cuerpo JSON:

```json
{ "title": "Estudiar CI/CD", "description": "Repasar el pipeline", "completed": false }
```

Usa una base de datos H2 en memoria, asi que no hay que instalar ninguna base de datos
(los datos se pierden al reiniciar la API).

### Ejecutar en local (requiere Java 17 o superior)

```bash
./gradlew test        # pruebas unitarias
./gradlew bootRun     # levanta la API en http://localhost:8080
./gradlew bootJar     # genera build/libs/to-do-list-api-0.0.1-SNAPSHOT.jar
```

Probar con curl:

```bash
curl -X POST localhost:8080/api/tasks -H "Content-Type: application/json" -d '{"title":"Mi primera tarea"}'
curl localhost:8080/api/tasks
curl -X PUT localhost:8080/api/tasks/1 -H "Content-Type: application/json" -d '{"title":"Mi primera tarea","completed":true}'
curl -X DELETE localhost:8080/api/tasks/1
```

## 2. Pipeline (`.gitlab-ci.yml`)

| # | Etapa | Que hace |
|---|-------|----------|
| 1 | **build** | Compila el proyecto y genera el jar `build/libs/to-do-list-api-0.0.1-SNAPSHOT.jar` |
| 2 | **test** | Ejecuta las 19 pruebas unitarias (JUnit 5 + Mockito + MockMvc) y publica el reporte en GitLab |
| 3 | **quality** | Revisa el estilo con Checkstyle y exige al menos 70 % de cobertura con JaCoCo |
| 4 | **packing** | Copia el jar a la instancia EC2 por `scp` |
| 5 | **deploy** | Detiene la version anterior y arranca la nueva con `nohup java -jar` por `ssh` |
| 6 | **verify** | Llama a `http://EC2_HOST:8080/health` hasta que la API responda |

Las etapas `packing`, `deploy` y `verify` solo corren en la rama principal (`main`).

## 3. Variables de GitLab

En el proyecto de GitLab: **Settings > CI/CD > Variables > Add variable**.

| Key | Type | Valor | Notas |
|-----|------|-------|-------|
| `AWS_KEY` | **File** | Pega el contenido completo del archivo `.pem` (incluye `-----BEGIN ...` y `-----END ...`) | GitLab guarda el contenido en un archivo temporal y `$AWS_KEY` contiene la ruta a ese archivo, por eso funciona `-i $AWS_KEY` |
| `EC2_HOST` | Variable | IP publica o DNS de la instancia, por ejemplo `3.145.138.105` | Asi no hay que dejar la IP escrita en el codigo |
| `EC2_USER` | Variable | `ubuntu` | Opcional, ese es el valor por defecto |

Recomendaciones: marca `AWS_KEY` como *Protected*, y si la rama `main` es protegida (lo es por defecto)
las variables protegidas estaran disponibles en el pipeline. Si tu rama principal no esta protegida,
desmarca *Protected* o el job no vera la clave.

> Nota: en el ejemplo de clase se usaba `chmod 600 /builds/202510/to-do-list.tmp/AWS_KEY`. Aqui se usa
> `chmod 600 "$AWS_KEY"`, que apunta al mismo archivo pero sin depender del nombre del grupo o del proyecto.

## 4. Preparar la instancia EC2

1. Crea una instancia **Ubuntu** (por ejemplo t2.micro / t3.micro) y descarga su par de claves `.pem`.
2. En el **Security Group** abre los puertos de entrada:
   - `22` (SSH), para que GitLab pueda conectarse.
   - `8080` (TCP personalizado), para poder llamar a la API desde internet.
3. Conectate e instala Java 17:

   ```bash
   ssh -i mi-clave.pem ubuntu@IP_DE_LA_INSTANCIA
   sudo apt update
   sudo apt install -y openjdk-17-jre-headless
   java -version
   mkdir -p /home/ubuntu/to-do-list-api
   ```

   (La carpeta tambien la crea el pipeline si no existe.)

4. Despues de un pipeline exitoso la API queda en `http://IP_DE_LA_INSTANCIA:8080/api/tasks`
   y el log en `/home/ubuntu/to-do-list-api/app.log`.

> Si la IP publica cambia al detener y encender la instancia, actualiza `EC2_HOST`
> (o asigna una Elastic IP para que no cambie).

## 5. Subir el proyecto a GitLab

```bash
git init
git add .
git commit -m "API To-Do con CI/CD"
git branch -M main
git remote add origin https://gitlab.com/TU_GRUPO/to-do-list.git
git push -u origin main
```

Si trabajas desde Windows, asegurate de que `gradlew` mantenga permiso de ejecucion
(`git update-index --chmod=+x gradlew`); el pipeline igual ejecuta `chmod +x ./gradlew` por si acaso.

## Estructura

```
src/main/java/com/example/todolist/
  ToDoListApiApplication.java   # clase principal
  model/Task.java               # entidad JPA
  repository/TaskRepository.java
  service/TaskService.java      # logica del CRUD
  controller/TaskController.java
  controller/HealthController.java
  exception/                    # 404 y errores de validacion
src/test/java/...               # pruebas unitarias del servicio y del controlador
config/checkstyle/checkstyle.xml
.gitlab-ci.yml
```
