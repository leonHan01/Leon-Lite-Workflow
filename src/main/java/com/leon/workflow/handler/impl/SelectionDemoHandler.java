package com.leon.workflow.handler.impl;

import com.leon.workflow.constant.HandlerPriority;
import com.leon.workflow.domain.dto.AlfredParam;
import com.leon.workflow.domain.dto.AlfredResult;
import com.leon.workflow.handler.AbstractEventHandler;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

import static com.leon.workflow.constant.AlfredConstant.AlfredMsgType.COPY_TO_CLIPBOARD;
import static com.leon.workflow.constant.AlfredConstant.AlfredMsgType.RUN_SCRIPT;

@Component
public class SelectionDemoHandler extends AbstractEventHandler {
    private static final Menu ROOT = new Menu("demo", "选择省份",
            new Menu("zhejiang", "浙江", city("hangzhou", "杭州", "0571"), city("ningbo", "宁波", "0574")),
            new Menu("jiangsu", "江苏", city("nanjing", "南京", "025"), city("suzhou", "苏州", "0512")));
    private static final String ROOT_QUERY = "pick " + ROOT.id();

    @Override
    public Boolean matchEvent(AlfredParam param, Boolean alreadyHaveResult) {
        List<String> words = param.getParams();
        return words.size() >= 2 && "pick".equals(words.getFirst()) && ROOT.id().equals(words.get(1));
    }

    @Override
    public Integer getPriority() {
        return HandlerPriority.HIGHEST;
    }

    @Override
    public Boolean breakNextHandlerIfHaveResult() {
        return true;
    }

    @Override
    public List<AlfredResult> doHandleAlfredEvent(AlfredParam param) {
        List<String> words = param.getParams();
        Menu current = ROOT;
        String query = ROOT_QUERY;
        String parentQuery = null;
        for (String id : words.subList(2, words.size())) {
            Menu child = current.childMenu(id);
            if (child == null) {
                return List.of(navigate("路径无效，返回上一级有效菜单", current.title(), query));
            }
            parentQuery = query;
            query += " " + child.id();
            current = child;
        }

        List<AlfredResult> results = new ArrayList<>();
        for (Choice choice : current.choices()) {
            results.add(choice.result(query));
        }
        if (parentQuery != null) {
            results.add(navigate("返回上一级", "重新选择", parentQuery));
        }
        return results;
    }

    private interface Choice {
        AlfredResult result(String menuQuery);
    }

    private record Menu(String id, String title, List<Choice> choices) implements Choice {
        Menu(String id, String title, Choice... choices) {
            this(id, title, List.of(choices));
        }

        Menu childMenu(String id) {
            for (Choice choice : choices) {
                if (choice instanceof Menu menu && menu.id().equals(id)) return menu;
            }
            return null;
        }

        public AlfredResult result(String menuQuery) {
            return navigate(title, "回车进入" + title, menuQuery + " " + id);
        }
    }

    private record Copy(String title, String value) implements Choice {
        public AlfredResult result(String menuQuery) {
            return AlfredResult.builder().title(title).subtitle(value)
                    .type(COPY_TO_CLIPBOARD).msgNeedToCopy(value).build();
        }
    }

    private static Menu city(String id, String name, String areaCode) {
        return new Menu(id, name, new Copy("复制区号", areaCode), new Copy("复制城市名", name));
    }

    private static AlfredResult navigate(String title, String subtitle, String nextQuery) {
        return AlfredResult.builder().title(title).subtitle(subtitle)
                .type(RUN_SCRIPT).autoComplete(nextQuery).build();
    }
}
