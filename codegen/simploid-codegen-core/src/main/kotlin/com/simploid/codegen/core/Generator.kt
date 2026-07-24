package com.simploid.codegen.core

import com.simploid.dsl.model.AppSpec
import java.nio.file.Path

interface Generator {
    fun generate(spec: AppSpec, outputDir: Path): List<Path>
}

abstract class BaseGenerator : Generator {

    protected fun packageName(spec: AppSpec): String {
        return "${spec.app.id}.generated"
    }

    protected fun entityPackage(spec: AppSpec): String = "${packageName(spec)}.entity"
    protected fun screenPackage(spec: AppSpec): String = "${packageName(spec)}.screen"
    protected fun navPackage(spec: AppSpec): String = "${packageName(spec)}.nav"
    protected fun diPackage(spec: AppSpec): String = "${packageName(spec)}.di"
    protected fun themePackage(spec: AppSpec): String = "${packageName(spec)}.theme"
    protected fun rulesPackage(spec: AppSpec): String = "${packageName(spec)}.rules"
    protected fun settingsPackage(spec: AppSpec): String = "${packageName(spec)}.settings"

    protected fun outputPath(outputDir: Path, pkg: String, fileName: String): Path {
        return outputDir.resolve(pkg.replace('.', '/')).resolve(fileName)
    }
}