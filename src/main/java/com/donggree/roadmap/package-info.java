/** 수강 로드맵. 회원이 앞으로 들을 과목을 저장하고, 졸업 요건 판정은 graduation에 맡긴다. 회원은 ID로만 참조한다. */
@org.springframework.modulith.ApplicationModule(
        allowedDependencies = {
            "global :: api",
            "global :: auth",
            "global :: diagnostics",
            "global :: entity",
            "curriculum",
            "graduation",
            "transcript",
            "transcript :: event",
            "user",
            "user :: event"
        })
package com.donggree.roadmap;
