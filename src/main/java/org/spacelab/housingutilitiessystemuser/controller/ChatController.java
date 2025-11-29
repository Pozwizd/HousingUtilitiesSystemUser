package org.spacelab.housingutilitiessystemuser.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.servlet.ModelAndView;

@Controller
public class ChatController {

    @GetMapping({ "/chat", "/chat/" })
    public ModelAndView chatPage() {
        return new ModelAndView("chat/chat")
                .addObject("pageTitle", "pages.chat")
                .addObject("pageActive", "chat");
    }
}
