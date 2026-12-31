Este projeto é uma aplicação de gerenciamento inteligente de estudos, desenvolvida com:
- Java 17
- Spring Boot 4
- Spring Security
- Spring Data JPA
- PostgreSQL
- Maven
  O objetivo é permitir que usuários organizem disciplinas, tópicos, sessões de estudo, revisões e acompanhem seu progresso.
  Antes de implementar qualquer funcionalidade:
1. Analise a estrutura existente do projeto.
2. Leia este arquivo e as instruções específicas dos diretórios envolvidos.
3. Reutilize componentes existentes sempre que possível.
4. Não duplique responsabilidades.
5. Não modifique funcionalidades existentes sem necessidade.
6. Não adicione dependências sem justificar sua necessidade.
7. Não invente abstrações ou padrões arquiteturais sem benefício concreto.
8. Não implemente funcionalidades fora do escopo solicitado.
9. Preserve a compatibilidade com Java 17 e Spring Boot 4.
10. Priorize código simples, legível, testável e manutenível.
- Controllers: responsáveis exclusivamente pela camada HTTP.
- Services: responsáveis pelas regras de negócio e orquestração.
- Repositories: responsáveis pelo acesso aos dados.
- Entities: representam as entidades persistidas.
- DTOs: definem os contratos de entrada e saída da API.
- Configurations: concentram configurações de infraestrutura e frameworks.
- Exceptions: concentram exceções específicas da aplicação.
  Não coloque regras de negócio nos controllers ou repositories.
- Utilize Spring Data JPA.
- Utilize PostgreSQL.
- Utilize UUID como identificador das entidades.
- Evite relacionamentos desnecessários.
- Defina corretamente as cardinalidades dos relacionamentos.
- Evite consultas N+1.
- Não exponha entidades diretamente nos endpoints.
- Preserve a integridade referencial.
- Utilize Spring Security para autenticação e autorização.
- Utilize BCrypt para hash de senhas.
- Nunca armazene senhas em texto puro.
- Nunca exponha informações sensíveis nas respostas.
- Segredos devem ser obtidos por variáveis de ambiente.
- Valide os dados de entrada.
- Proteja endpoints que exigem autenticação.
- Utilize nomes claros e descritivos.
- Prefira composição em vez de herança quando apropriado.
- Evite métodos excessivamente grandes.
- Evite classes com múltiplas responsabilidades.
- Evite comentários que apenas repetem o código.
- Trate exceções adequadamente.
- Evite código duplicado.
- Não utilize Lombok indiscriminadamente.
- Crie testes para regras de negócio importantes.
- Teste cenários positivos e negativos.
- Utilize testes de integração quando necessário.
- Não considere uma funcionalidade concluída sem verificar sua compilação e seus testes.
  Para cada tarefa:
1. Analise o contexto e os arquivos relacionados.
2. Identifique quais arquivos precisam ser criados ou modificados.
3. Explique brevemente a abordagem.
4. Implemente somente o necessário.
5. Execute ou indique os testes pertinentes.
6. Informe as alterações realizadas.
7. Informe limitações ou decisões que precisam da aprovação do desenvolvedor.
- Não altere o pom.xml sem necessidade.
- Não remova funcionalidades existentes.
- Não crie camadas ou interfaces apenas por formalidade.
- Não faça refatorações gerais quando a tarefa exigir apenas uma implementação específica.
- Não assuma decisões de negócio que não foram especificadas.
- As classes, métodos e variáveis devem ser escritas em inglês