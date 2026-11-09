<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="title" value="Register"/>
<%@ include file="../includes/header.jsp" %>
<div class="row justify-content-center">
    <div class="col-md-5">
        <h1 class="h3 mb-3">Create an account</h1>
        <form method="post" action="${pageContext.request.contextPath}/register" class="card card-body">
            <input type="hidden" name="_csrf" value="${sessionScope.csrf}">
            <div class="mb-3">
                <label for="email" class="form-label">Email</label>
                <input type="email" class="form-control" id="email" name="email" maxlength="120" value="<c:out value='${form.email}'/>" required autofocus>
            </div>
            <div class="row">
                <div class="col-md-6 mb-3">
                    <label for="firstName" class="form-label">First name</label>
                    <input type="text" class="form-control" id="firstName" name="firstName" maxlength="60" value="<c:out value='${form.firstName}'/>" required>
                </div>
                <div class="col-md-6 mb-3">
                    <label for="lastName" class="form-label">Last name</label>
                    <input type="text" class="form-control" id="lastName" name="lastName" maxlength="60" value="<c:out value='${form.lastName}'/>" required>
                </div>
            </div>
            <div class="mb-3">
                <label for="password" class="form-label">Password</label>
                <input type="password" class="form-control" id="password" name="password" minlength="8" required>
                <div class="form-text">At least 8 characters.</div>
            </div>
            <div class="mb-3">
                <label for="confirm" class="form-label">Confirm password</label>
                <input type="password" class="form-control" id="confirm" name="confirm" minlength="8" required>
            </div>
            <button type="submit" class="btn btn-primary">Register</button>
        </form>
        <p class="mt-3">Already registered? <a href="${pageContext.request.contextPath}/login">Log in</a></p>
    </div>
</div>
<%@ include file="../includes/footer.jsp" %>
