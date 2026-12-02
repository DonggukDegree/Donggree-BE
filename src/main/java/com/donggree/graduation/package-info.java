@org.springframework.modulith.ApplicationModule(
        allowedDependencies = {
            "global :: api",
            "global :: auth",
            "global :: diagnostics",
            "transcript",
            "curriculum",
            // 학업 리포트 입구에서 동국대 학생 여부만 확인한다.
            "user"
        })
package com.donggree.graduation;
