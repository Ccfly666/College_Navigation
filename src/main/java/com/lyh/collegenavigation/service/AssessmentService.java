package com.lyh.collegenavigation.service;

import com.lyh.collegenavigation.dto.UserChoice;
import com.lyh.collegenavigation.entity.PredictContent;
import org.springframework.stereotype.Service;

import java.util.ArrayList;

@Service
public class AssessmentService {
    private static final String[] TYPE = {"实践型(R)", "研究型(I)", "艺术型(A)", "社会型(S)", "企业型(E)", "常规型(C)"};
    private static final String[] TYPE_INFO = {
        "喜欢现实性的实在的工作，如机械维修、木匠活、烹饪、电气技术、管子工、电工、机械工、摄影师、制图员等，也称“体能取向”、“机械取向”。这类人通常具有机械技能和体力，喜欢户外工作，乐于使用各种工具和机器设备。这种人喜欢同事务而不是人打交道的工作。他们真诚、谦逊、敏感、务实、朴素、节俭、腼腆。",
        "喜欢各种研究型工作，如:实验室研究员、医师、产品检验员、数学、物理学、化学、生物学等自然科学研究者、图书馆技师、计算机程序编制者和电子技术工作者等等。这类人通常具有较高的数学和科研能力，喜欢独立工作，喜欢解决问题;喜欢同观念而不是人或事务打交道。他们逻辑性强、好奇、聪明、仔细、独立、安详、俭朴。",
        "喜欢艺术性的工作，如:音乐、舞蹈、唱歌、演员、艺术家、美术家、音乐家、设计师、编辑、作家和文艺评论家等。这种取向类型的人往往具有某些艺术上的技能，喜欢创造性的工作,富于想象力。这类人通常喜欢同观念而不是事务打交道的工作。他们较开放、好想象、独立、有创造性。",
        "喜欢社会交往性工作，如教师、教育行政人员、社会学家、社会工作者、咨询顾问、护士等。这类人通常喜欢周围有别人存在，对别人的事很有兴趣，乐于帮助别人解决难题。这种人喜欢与人而不是事务打交道的工作。他们助人为乐、有责任心、热情、善于合作、富于理想、友好、善良、慷慨、耐心。",
        "喜欢推销、服务、管理、企事业领导、经理、商业主任、销售员和人寿保险员等。这类人通常具有领导才能和口才，对金钱和权利感兴趣，喜欢影响、控制别人。这种人喜欢同人和观念而不是事务打交道的工作。他们爱户外交际、冒险、精力充沛、乐观、和蔼、细心、抱负心强。",
        "喜欢传统性的工作，如:记账、秘书、办事员，以及测算办公室人员、接待员、文件档案管理员、秘书、打字员、会计、出纳员等工作。这种人有很好的数字和计算能力，喜欢室内工作，乐于整理、安排事务。他们往往喜欢同文字、数字打交道的工作，比较顺从、务实、细心、节俭、做事利索、很有条理性、有耐性。"
    };
    private static final String[] STUDY_INFO_1 = {
        "你更偏向于理论学科!", "你的追求是专业就业稳定性!", "你更倾向数理逻辑分析强的理科专业!", "你更在意的是短期内获得职业技能并进入职场!"
    };
    private static final String[] STUDY_INFO_2 = {
        "你更偏向于实践学科!", "你的追求是兴趣至上!", "你更青睐人文社科类重视思辨与表达的文科专业!", "你更在意的是长期学术积累和潜在的研究生深造机会!"
    };

    public PredictContent evaluate(UserChoice userChoice) {
        PredictContent predictContent = new PredictContent();
        ArrayList<String> studythink = new ArrayList<>();
        ArrayList<Integer> typerate = new ArrayList<>();
        int[] result = new int[10];
        int[] answers = userChoice.getAnswer_choose();
        if (answers == null || answers.length != 124) {
            throw new IllegalArgumentException("必须提交124道题的答案");
        }
        for (int answer : answers) {
            if (answer != 1 && answer != 2) {
                throw new IllegalArgumentException("答案选项只能为1或2");
            }
        }
        for (int i = 0; i < 120; i++) {
            if (answers[i] == 1) {
                result[i / 20]++;
            }
        }
        for (int i = 120; i < 124; i++) {
            if (answers[i] == 1) {
                result[i - 114]++;
            }
        }
        int max = result[0];
        int maxidx = 0;
        for (int i = 1; i < 6; i++) {
            if (max < result[i]) {
                max = result[i];
                maxidx = i;
            }
        }
        for (int i = 0; i < 6; i++) {
            typerate.add((int) (result[i] / 20.0F * 100));
        }
        predictContent.setTyperate(typerate);
        predictContent.setType(TYPE[maxidx]);
        predictContent.setTag(maxidx);
        predictContent.setTypeinfo(TYPE_INFO[maxidx]);
        for (int i = 6; i < 10; i++) {
            studythink.add(result[i] == 1 ? STUDY_INFO_1[i - 6] : STUDY_INFO_2[i - 6]);
        }
        predictContent.setStudythink(studythink);
        return predictContent;
    }
}
