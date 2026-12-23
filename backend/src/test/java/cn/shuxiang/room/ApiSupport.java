package cn.shuxiang.room;

import com.fasterxml.jackson.databind.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
abstract class ApiSupport {
    @Autowired MockMvc mvc;
    @Autowired Store db;
    @Autowired ObjectMapper json;

    MockHttpSession login(String name) throws Exception {
        var response=mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(db.encode(Map.of("username",name,"password","Read@2026!")))).andReturn();
        assertThat(response.getResponse().getStatus()).isEqualTo(200);
        return (MockHttpSession) response.getRequest().getSession(false);
    }

    JsonNode call(MockHttpSession session,MockHttpServletRequestBuilder request,Object input,int code) throws Exception {
        if (session!=null) request.session(session);
        if (input!=null) request.contentType(MediaType.APPLICATION_JSON).content(db.encode(input));
        var result=mvc.perform(request.with(csrf())).andReturn().getResponse();
        var content=result.getContentAsString(StandardCharsets.UTF_8);
        assertThat(result.getStatus()).as(content).isEqualTo(code);
        return json.readTree(content);
    }
    JsonNode getOk(MockHttpSession s,String path) throws Exception { return call(s,get("/api"+path),null,200); }
    JsonNode postOk(MockHttpSession s,String path,Object body) throws Exception { return call(s,post("/api"+path),body,200); }

    long member(MockHttpSession s,String card) throws Exception {
        return postOk(s,"/members",Map.of("name","测试读者","cardNo",card,"active",true)).get("id").asLong();
    }
    JsonNode newBook(MockHttpSession s) throws Exception {
        return postOk(s,"/books",Map.of("title","水边的书屋","author","测试作者","category","乡土文化","shelf","A1","quantity",2));
    }
    JsonNode newEvent(MockHttpSession s,int seats) throws Exception {
        return postOk(s,"/events",Map.of("title","山水与诗歌","kind","朗读","location","村口","host","李老师",
            "startsAt",db.now().minusMinutes(2),"endsAt",db.now().plusMinutes(60),"capacity",seats));
    }
    long template(String name) {return db.one("select id from flow_template where name=?",name).id();}
    Map<String,Object> approval(int step,String action) {return Map.of("stepNo",step,"action",action,"comment","处理意见");}
}
