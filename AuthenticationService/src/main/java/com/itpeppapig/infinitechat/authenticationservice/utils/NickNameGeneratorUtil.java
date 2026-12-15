package com.itpeppapig.infinitechat.authenticationservice.utils;

import java.util.Random;

public class NickNameGeneratorUtil {

    static String [] adjectives = {"粘人的", "聪明的", "懒惰的", "勤奋的", "笨笨的", "蠢蠢的", "可爱的", "活泼的", "温柔的", "快乐的", "勇敢的"};

    static String [] animals = {"小狗", "小猫", "兔子", "老虎", "小猪", "燕子", "熊猫", "狮子", "长颈鹿", "乌鸦", "牛马", "吗喽", "大象", "企鹅"};

    public static String generateNickName() {
        Random random = new Random();
        String adj = adjectives[random.nextInt(adjectives.length)];
        String a = animals[random.nextInt(animals.length)];

        return adj + a;
    }

}
