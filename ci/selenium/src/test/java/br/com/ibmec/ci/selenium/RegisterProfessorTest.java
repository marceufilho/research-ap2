package br.com.ibmec.ci.selenium;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

/**
 * End-to-end UI test: register a brand-new professor through the real frontend.
 *
 * <p>It drives a Chrome browser running in the separate "selenium" container
 * (RemoteWebDriver -> http://selenium:4444) and points it at the frontend
 * (http://frontend/register). A course already exists because the pipeline's
 * "Seed course" stage runs first, so the "Cursos" dropdown is populated.
 *
 * <p>Both URLs come from system properties set by the Jenkinsfile:
 *   -DremoteUrl=http://selenium:4444  -DbaseUrl=http://frontend
 */
class RegisterProfessorTest {

  private RemoteWebDriver driver;
  private WebDriverWait wait;

  private final String remoteUrl = System.getProperty("remoteUrl", "http://selenium:4444");
  private final String baseUrl = System.getProperty("baseUrl", "http://frontend");

  @BeforeEach
  void setUp() throws Exception {
    ChromeOptions options = new ChromeOptions();
    // Flags that keep headless Chrome stable inside a container.
    options.addArguments("--no-sandbox", "--disable-dev-shm-usage", "--disable-gpu");
    driver = new RemoteWebDriver(new URL(remoteUrl), options);
    wait = new WebDriverWait(driver, Duration.ofSeconds(20));
  }

  @AfterEach
  void tearDown() {
    if (driver != null) {
      driver.quit();
    }
  }

  @Test
  void registersANewProfessorThroughTheUi() {
    // A unique email AND unique lattesUrl per run — both are UNIQUE in the DB,
    // so reusing either would return 409. currentTimeMillis() keeps them fresh.
    long unique = System.currentTimeMillis();
    String email = "sel" + unique + "@ci.test";
    String lattesUrl = "https://lattes.cnpq.br/" + unique;

    driver.get(baseUrl + "/register");

    // The inputs are plain react-hook-form fields located by their name attribute.
    wait.until(ExpectedConditions.visibilityOfElementLocated(By.cssSelector("input[name='name']")))
        .sendKeys("Selenium Professor");
    driver.findElement(By.cssSelector("input[name='email']")).sendKeys(email);
    driver.findElement(By.cssSelector("input[name='lattesUrl']")).sendKeys(lattesUrl);
    driver.findElement(By.cssSelector("input[name='password']")).sendKeys("secret123");

    // "Cursos" is a MUI <Select multiple>: a combobox that opens a listbox in a
    // portal. Open it, click the first option, then close the menu by clicking
    // the invisible backdrop so it stops covering the submit button.
    wait.until(ExpectedConditions.elementToBeClickable(By.cssSelector("[role='combobox']"))).click();
    wait.until(ExpectedConditions.elementToBeClickable(By.cssSelector("li[role='option']"))).click();
    List<WebElement> backdrops = driver.findElements(By.cssSelector(".MuiBackdrop-root"));
    if (!backdrops.isEmpty()) {
      backdrops.get(0).click();
    }

    // Submit the form ("Criar conta").
    wait.until(ExpectedConditions.elementToBeClickable(By.xpath("//button[@type='submit']"))).click();

    // Success is shown as a heading "Cadastro recebido!".
    WebElement success =
        wait.until(
            ExpectedConditions.visibilityOfElementLocated(
                By.xpath("//*[contains(text(),'Cadastro recebido!')]")));
    assertTrue(success.isDisplayed(), "Expected the 'Cadastro recebido!' success panel");
  }
}
