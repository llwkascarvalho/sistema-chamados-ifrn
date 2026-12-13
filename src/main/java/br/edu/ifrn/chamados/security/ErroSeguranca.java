package br.edu.ifrn.chamados.security;

import java.io.IOException;
import java.time.OffsetDateTime;
import jakarta.servlet.http.*;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;
import br.edu.ifrn.chamados.exception.ErroResponse;
import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class ErroSeguranca {
    private final JsonMapper jsonMapper;

    public void responder(HttpServletRequest request, HttpServletResponse response,
            int status, String mensagem) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(jsonMapper.writeValueAsString(
                new ErroResponse(OffsetDateTime.now(), status, mensagem, request.getRequestURI())));
    }
}
