/*
 * Copyright 2015, The Querydsl Team (http://www.querydsl.com/team)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * http://www.apache.org/licenses/LICENSE-2.0
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.querydsl.maven;

import com.querydsl.sql.RelationalPath;
import com.querydsl.sql.schema.DdlDialect;
import com.querydsl.sql.schema.DdlGenerator;
import com.querydsl.sql.schema.QueryTypeSchemaReader;
import com.querydsl.sql.schema.Table;
import com.querydsl.sql.schema.UnsupportedDdlException;
import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.lang.reflect.Modifier;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.apache.maven.artifact.DependencyResolutionRequiredException;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.LifecyclePhase;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.apache.maven.plugins.annotations.ResolutionScope;
import org.apache.maven.project.MavenProject;

/**
 * Renders the DDL of {@code querydsl-sql-schema} tables. Without {@code outputFile} the script goes
 * to standard output, which makes {@code mvn -q} usable as an Atlas external schema program.
 */
@Mojo(
    name = "schema-ddl",
    defaultPhase = LifecyclePhase.PROCESS_CLASSES,
    requiresDependencyResolution = ResolutionScope.COMPILE,
    threadSafe = true)
public class SchemaDdlMojo extends AbstractMojo {

  @Parameter(defaultValue = "${project}", required = true, readonly = true)
  private MavenProject project;

  /** POSTGRESQL, MYSQL or MARIADB */
  @Parameter(property = "querydsl.dialect", required = true)
  private String dialect;

  /** packages of the compiled project scanned for {@code Table} subclasses */
  @Parameter private List<String> packages;

  /** table classes to include, also classic Q-classes and classes from dependencies */
  @Parameter private List<String> classes;

  @Parameter(property = "querydsl.outputFile")
  private File outputFile;

  @Parameter(property = "querydsl.delimiter", defaultValue = ";")
  private String delimiter = ";";

  @Parameter(property = "querydsl.skip", defaultValue = "false")
  private boolean skip;

  @Override
  public void execute() throws MojoExecutionException, MojoFailureException {
    if (skip) {
      return;
    }
    DdlDialect ddlDialect;
    try {
      ddlDialect = DdlDialect.forName(dialect);
    } catch (IllegalArgumentException e) {
      throw new MojoFailureException(e.getMessage(), e);
    }
    try (var loader = new URLClassLoader(buildClasspath(), getClass().getClassLoader())) {
      var tables = findTables(loader);
      if (tables.isEmpty()) {
        throw new MojoFailureException("No tables found in packages " + packages + " or classes");
      }
      writeScript(
          DdlGenerator.of(ddlDialect).createScript(QueryTypeSchemaReader.read(tables), delimiter));
    } catch (IOException e) {
      throw new MojoExecutionException(e.getMessage(), e);
    } catch (IllegalArgumentException | UnsupportedDdlException e) {
      throw new MojoFailureException(e.getMessage(), e);
    }
  }

  private URL[] buildClasspath() throws MojoExecutionException {
    try {
      List<URL> urls = new ArrayList<>();
      for (String element : project.getCompileClasspathElements()) {
        urls.add(new File(element).toURI().toURL());
      }
      return urls.toArray(new URL[0]);
    } catch (DependencyResolutionRequiredException | MalformedURLException e) {
      throw new MojoExecutionException(e.getMessage(), e);
    }
  }

  private List<RelationalPath<?>> findTables(ClassLoader loader)
      throws IOException, MojoFailureException {
    List<RelationalPath<?>> tables = new ArrayList<>();
    if (classes != null) {
      for (String className : classes) {
        tables.add(QueryTypeSchemaReader.instance(loadClass(loader, className)));
      }
    }
    if (packages != null) {
      var root = Path.of(project.getBuild().getOutputDirectory());
      for (String pkg : packages) {
        var dir = root.resolve(pkg.replace('.', File.separatorChar));
        if (!Files.isDirectory(dir)) {
          continue;
        }
        try (Stream<Path> files = Files.walk(dir)) {
          for (Path file : files.sorted().toList()) {
            var name = root.relativize(file).toString();
            if (name.endsWith(".class") && !name.contains("$")) {
              var type =
                  loadClass(
                      loader,
                      name.substring(0, name.length() - ".class".length())
                          .replace(File.separatorChar, '.'));
              if (Table.class.isAssignableFrom(type) && !Modifier.isAbstract(type.getModifiers())) {
                tables.add(QueryTypeSchemaReader.instance(type));
              }
            }
          }
        }
      }
    }
    return tables;
  }

  private static Class<?> loadClass(ClassLoader loader, String className)
      throws MojoFailureException {
    try {
      return Class.forName(className, true, loader);
    } catch (ClassNotFoundException | LinkageError e) {
      throw new MojoFailureException("Cannot load " + className, e);
    }
  }

  private void writeScript(String script) throws IOException {
    if (outputFile == null) {
      var out = new PrintStream(System.out, true, StandardCharsets.UTF_8);
      out.print(script);
      out.flush();
      return;
    }
    var parent = outputFile.getParentFile();
    if (parent != null) {
      Files.createDirectories(parent.toPath());
    }
    Files.writeString(outputFile.toPath(), script, StandardCharsets.UTF_8);
    getLog().info("Wrote " + outputFile);
  }

  public void setProject(MavenProject project) {
    this.project = project;
  }

  public void setDialect(String dialect) {
    this.dialect = dialect;
  }

  public void setPackages(List<String> packages) {
    this.packages = packages;
  }

  public void setClasses(List<String> classes) {
    this.classes = classes;
  }

  public void setOutputFile(File outputFile) {
    this.outputFile = outputFile;
  }

  public void setDelimiter(String delimiter) {
    this.delimiter = delimiter;
  }

  public void setSkip(boolean skip) {
    this.skip = skip;
  }
}
